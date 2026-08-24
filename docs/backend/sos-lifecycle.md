# SOS Incident Lifecycle (FREQ-BE-002)

Bu doküman, Frekans Backend'in SOS olay yaşam döngüsünü, filtreleme sözleşmesini ve
operasyonel durum yönetimini tanımlar.

> **Bu MVP'de reopen (`RESOLVED -> ACTIVE`) desteklenmez.** Kapanmış bir olayı yeniden
> açmak için bir endpoint, servis metodu veya domain davranışı yoktur ve veritabanı
> kısıtları da bunu engellemez şekilde tasarlanmamıştır — durum geçişi tek yönlüdür.

---

## 1. Durum diyagramı

```text
        POST /api/sos
              |
              v
        +-----------+
        |  (NEW)    |   olusturma olayi, ayri bir veritabani durumu degildir
        +-----------+
              |
              v
   +----------------------+
   |       ACTIVE         |<--+  ACTIVE -> ACTIVE : zararsiz no-op
   |  resolved_at IS NULL |---+
   +----------------------+
              |
              | PATCH /api/sos/{messageId}/resolve
              v
   +--------------------------+
   |       RESOLVED           |<--+  RESOLVED -> RESOLVED : idempotent no-op
   | resolved_at IS NOT NULL  |---+  (orijinal resolved_at korunur)
   +--------------------------+
              |
              X   RESOLVED -> ACTIVE yoktur (reopen desteklenmez)
```

`NEW` kavramsal bir oluşturma olayıdır; üçüncü bir kalıcı veritabanı durumu **değildir**.
Kalıcı durumlar yalnızca `ACTIVE` ve `RESOLVED`'dır.

## 2. İzin verilen geçişler

| Geçiş | Sonuç | Not |
|---|---|---|
| `NEW -> ACTIVE` | Her zaman | Yeni SOS daima `ACTIVE` olarak kalıcılaşır (`resolvedAt = null`) |
| `ACTIVE -> RESOLVED` | İzinli | `resolvedAt` ve `updatedAt` set edilir |
| `ACTIVE -> ACTIVE` | Zararsız no-op | Ayrı bir operasyon yoktur; oluşturma zaten `ACTIVE` üretir |
| `RESOLVED -> RESOLVED` | İdempotent no-op | Yeni yan etki yok, **orijinal `resolvedAt` değişmez** |

## 3. Yasak geçişler

| Geçiş | Davranış |
|---|---|
| `RESOLVED -> ACTIVE` | **Desteklenmez.** Reopen operasyonu bu MVP'de yoktur. |

Bu kural üç katmanda birden korunur:

1. **Domain:** `SosMessage` üzerinde yalnızca `resolve(...)` vardır; durumu `ACTIVE`'e geri
   çeviren bir metot bulunmaz.
2. **API:** Durum yazan tek endpoint `PATCH /api/sos/{messageId}/resolve`'dur.
   `POST /api/sos` mevcut bir `messageId` için idempotent okuma yapar, durumu **sıfırlamaz** —
   yani relay nedeniyle tekrar ulaşan bir SOS kapanmış olayı yeniden açmaz.
3. **Veritabanı:** `chk_sos_messages_resolved_at` kısıtı `ACTIVE` bir satırda `resolved_at`
   dolu olmasını reddeder; bu da yarım kalmış bir "reopen"in sessizce veri bırakmasını önler.

---

## 4. Resolve endpoint sözleşmesi

```http
PATCH /api/sos/{messageId}/resolve
```

| Durum | HTTP | Gövde | Yan etki |
|---|---|---|---|
| Bilinmeyen `messageId` | `404` | `ApiErrorResponse` | **Yok** |
| Mevcut `ACTIVE` SOS | `200` | `SosResponse` (`status=RESOLVED`) | `status`, `resolvedAt`, `updatedAt` güncellenir |
| Mevcut `RESOLVED` SOS | `200` | `SosResponse` (`status=RESOLVED`) | **Yok** — orijinal `resolvedAt` korunur |
| Geçersiz UUID formatı | `400` | `ApiErrorResponse` | Yok |

Endpoint hem **konumlu** hem **konumsuz** SOS için çalışır; koordinat varlığı yaşam
döngüsünü hiçbir şekilde etkilemez.

Başarılı yanıt gövdesi `SosResponse`'tur ve şu alanlarla genişletilmiştir:

```json
{
  "messageId": "…",
  "latitude": null,
  "longitude": null,
  "status": "RESOLVED",
  "resolvedAt": "2026-08-22T10:15:30.123456Z",
  "updatedAt": "2026-08-22T10:15:30.123456Z"
}
```

> `status`, `resolvedAt` ve `updatedAt` alanları `POST /api/sos` ve
> `GET /api/sos/{messageId}` yanıtlarına da eklenmiştir. Bu **ek** bir genişlemedir;
> mevcut alanların adı, tipi veya anlamı değişmemiştir.

---

## 5. Sorgu filtresi sözleşmesi

```http
GET /api/sos?status=ACTIVE
GET /api/sos?status=RESOLVED
GET /api/sos?provinceCode=55
GET /api/sos?since=2026-08-22T10:00:00Z
GET /api/sos?status=ACTIVE&provinceCode=55&since=2026-08-22T10:00:00Z
```

| Parametre | Tip | Zorunlu | Anlam |
|---|---|---|---|
| `status` | `ACTIVE` \| `RESOLVED` | Hayır | Yaşam döngüsü durumu |
| `provinceCode` | `short` (1–81) | Hayır | Çözümlenmiş il kodu |
| `since` | ISO-8601 instant | Hayır | `receivedAt >= since` (sınır **dahil**) |

- Filtreler birbirleriyle **AND** ile birleşir ve birlikte doğru çalışır.
- Hiç filtre verilmezse tüm kayıtlar döner (mevcut davranış korunur).
- Sonuçlar her zaman `receivedAt DESC` sırasındadır (mevcut sıralama davranışı).

### Hatalı girdi davranışı

Geçersiz filtre girdisi **500 değil, kontrollü 4xx** üretir:

| Girdi | HTTP |
|---|---|
| `status=FOO` / `status=active` (harf uyuşmazlığı) | `400` |
| `since=not-a-timestamp` | `400` |
| `provinceCode=abc` | `400` |

Bunlar `GlobalExceptionHandler#handleTypeMismatch` tarafından yakalanır ve projenin
mevcut `ApiErrorResponse` sözleşmesiyle döner; hatalı alan `validationErrors` içinde
adıyla birlikte raporlanır (enum'lar için izin verilen değerler listelenir).

### Filtre implementasyon yaklaşımı

`JpaSpecificationExecutor` + `SosMessageSpecifications.matching(...)` kullanılır.

**Neden:** Controller'da if/else matrisi istenmiyordu ve yeni bağımlılık eklenemezdi.
`JpaSpecificationExecutor` zaten Spring Data JPA'nın parçasıdır.

Önce `(:param is null or m.x = :param)` biçiminde tek bir JPQL sorgusu denendi; bu yaklaşım
PostgreSQL'de **`ERROR: could not determine data type of parameter`** ile başarısız oldu,
çünkü sürücü bağlanmamış bir parametrenin yalnızca `? is null` bağlamındaki tipini
çıkaramıyor. Specification yaklaşımında **yalnızca gerçekten verilen filtreler** SQL'e
eklenir; bu hem bu sorunu tamamen ortadan kaldırır hem de `V6` ile gelen
`(status, received_at)` / `(status, province_code)` indekslerinin kullanılabilmesini sağlar.

---

## 6. `since` zaman damgası semantiği ve gerekçesi

**Seçim: `receivedAt`** (SOS'un backend'e ulaşma zamanı).

Modelde iki zaman damgası vardır:

| Alan | Kaynak | Karakter |
|---|---|---|
| `createdAt` | İstemci cihaz | Cihazın bildirdiği oluşturma anı |
| `receivedAt` | Backend | Kaydın backend'e ulaştığı an |

`receivedAt` seçildi çünkü:

1. **Relay gerçekliği.** Frekans bir mesh/relay sistemidir. Bir SOS saatler önce
   oluşturulup çok sonra backend'e ulaşabilir. `createdAt` üzerinden filtrelenseydi,
   operatörün imlecinden *önce oluşturulmuş ama sonra ulaşmış* bir olay o operatör için
   kalıcı olarak görünmez olurdu — afet senaryosunda kabul edilemez bir kayıp.
2. **Sunucu otoritesi.** `createdAt` cihazdan gelir; saat kayması, yanlış saat dilimi veya
   hatalı istemci nedeniyle keyfî olabilir. `receivedAt` backend tarafından üretilir ve
   backend'in kendi alım sırasına göre monotondur.
3. **Mevcut konvansiyon.** Kod tabanı `receivedAt`'i zaten operasyonel eksen olarak
   kullanıyor: `findAllByOrderByReceivedAtDesc()`, `SosMapPointResponse.receivedAt`,
   `idx_sos_messages_received_at` ve panel listesinin "Alınma Zamanı" kolonu.

Sınır **dahildir** (`>=`), böylece `since = <son görülen receivedAt>` şeklinde ilerleyen bir
operatör imleci hiçbir olayı atlamaz.

> **Hassasiyet notu:** PostgreSQL `timestamptz` mikrosaniye saklar, Java `Instant`
> nanosaniye taşır. `since` değeri olarak *kalıcılaşmış* değer kullanılmalıdır; bir POST
> yanıtından okunan nanosaniyeli `receivedAt` doğrudan `since` olarak verilirse o kaydın
> kendisi sınırın dışında kalabilir.

---

## 7. Aktif-yalnızca harita kuralı

```http
GET /api/map/sos
```

Bu endpoint **geçmişi değil, açık operasyonel olayları** temsil eder.

| Durum | Koordinat | Marker |
|---|---|---|
| `ACTIVE` | Var | **Evet** |
| `RESOLVED` | Var | Hayır |
| `ACTIVE` | Yok | Hayır (olay yine de geçerlidir) |
| `RESOLVED` | Yok | Hayır |

Uygulama: `findByStatusOrderByReceivedAtDesc(ACTIVE)` ile durum veritabanında süzülür,
ardından `SosMessage::hasKnownLocation` ile koordinatı olmayanlar elenir. Null koordinat
hiçbir zaman NPE/500 üretmez.

> **Çözülmüş olaylar silinmez.** Haritadan düşmeleri yalnızca sorgu süzmesiyle olur;
> kayıtlar tarihsel veri olarak veritabanında kalır ve `GET /api/sos/{messageId}` ile
> `GET /api/sos?status=RESOLVED` üzerinden erişilebilir.

## 8. Aktif-yalnızca il yoğunluk/severity kuralı

```http
GET /api/map/provinces
```

İl bazlı operasyonel yoğunluk **yalnızca `ACTIVE`** olaylardan hesaplanır
(`countSosByProvince(SosStatus.ACTIVE)`).

Örnek: bir ilde 8 `RESOLVED` + 2 `ACTIVE` SOS varsa, operasyonel sayı **2**'dir, 10 değil.
`RESOLVED` satırlar aktif severity'yi etkilemeye devam etmez.

Severity eşikleri değişmemiştir (`>=10 RED`, `>=3 YELLOW`, aksi `GREEN`) — değişen tek şey,
eşiğe giren sayının artık aktif olay sayısı olmasıdır.

Bir ilin tüm olayları çözüldüğünde il, sonuç listesinden tamamen düşer. Bu, hiç SOS'u
olmayan illerin zaten listelenmemesiyle tutarlıdır ve `sos-map.html` bu durumu
`?? 0` / `?? "GREEN"` ile zaten null-safe biçimde ele almaktadır.

## 9. Konumsuz (locationless) SOS davranışı

Konumsuz SOS bir **hata değil, geçerli bir olaydır**.

- `latitude = null` ve `longitude = null` ile SOS oluşturulabilir.
- `provinceCode` null kalabilir; `ProvinceResolver` yalnızca **iki koordinat da** doluyken
  çalışır (bu davranış değiştirilmemiştir).
- Yeni konumsuz SOS `ACTIVE` olarak kalıcılaşır.
- Konumsuz SOS **resolve edilebilir**.
- `GET /api/sos/{messageId}` konumsuz bir `RESOLVED` olayı doğru şekilde döndürür.
- Harita API'leri onun için marker üretmez.
- Marker üretilmemesi, olayın **olay/özet sayımlarından düşmesi anlamına gelmez**.
- Harita/panel/özet yollarının hiçbiri null koordinat veya null il nedeniyle NPE üretmez.

## 10. Bilinmeyen konum operasyonel özeti

```http
GET /api/sos/summary
```

```json
{
  "activeSos": 17,
  "resolvedSos": 43,
  "activeUnknownLocation": 3
}
```

| Alan | Tanım |
|---|---|
| `activeSos` | Toplam `ACTIVE` olay sayısı — konumsuz `ACTIVE` olaylar **dahil** |
| `resolvedSos` | Toplam `RESOLVED` olay sayısı |
| `activeUnknownLocation` | Normal bir coğrafi marker olarak gösterilemeyen `ACTIVE` olaylar |

**"Bilinmeyen konum" yüklemi:** `latitude IS NULL OR longitude IS NULL`.

Bu, önceki görevle yerleşen konumsuz kurallarıyla birebir hizalıdır: harita marker filtresi
`latitude != null && longitude != null` olduğundan, bunu sağlamayan her olay marker
üretemez. Yalnızca bir koordinatı bilinen kısmi kayıtlar da (mevcut testlerin kabul ettiği
bir durum) bu tanıma dahildir — böylece `activeSos - activeUnknownLocation` tam olarak
haritada marker olarak görünen açık olay sayısına eşittir.

**Endpoint adı gerekçesi:** Üç metriğin ikisi (`activeSos`, `resolvedSos`) saf SOS yaşam
döngüsü sayımlarıdır ve haritayla ilgisi yoktur; bu nedenle metrik `/api/map/*` altına değil,
mevcut `/api/sos` ağacına yerleştirilmiştir. Spring MVC'nin `PathPatternParser`'ı literal
segmenti değişken segmente tercih ettiğinden `/api/sos/summary`, `/api/sos/{messageId}` ile
çakışmaz; bu davranış testle de doğrulanmıştır. Bilinçli olarak geniş bir istatistik API'si
tanımlanmamış, yalnızca görevin gerektirdiği minimum özet eklenmiştir.

---

## 11. Transaction ve eşzamanlılık kararı

**Transaction sınırı:** `SosMessageService#resolve` üzerinde `@Transactional` (servis
katmanı). Controller yalnızca HTTP çevirisi yapar; yaşam döngüsü kuralları ve zaman damgası
üretimi servis/domain katmanındadır. Repository yalnızca kalıcılık/sorgulama sorumluluğunu
taşır.

**Yazma mekanizması:** JPA yönetilen entity + dirty checking. `resolve()` durumu
değiştirmediğinde Hibernate hiçbir `UPDATE` üretmez — idempotentlik veritabanı seviyesinde
de gerçek bir no-op'tur.

**Eşzamanlılık kontrolü:** `findByMessageIdForUpdate` üzerinde
`@Lock(LockModeType.PESSIMISTIC_WRITE)` (satır kilidi). Yalnızca resolve akışı kilit alır;
okuma yolları kilitsizdir.

Yakın-eşzamanlı iki resolve çağrısında:

1. T1 satırı kilitler, `ACTIVE` görür, `RESOLVED` yazar, commit eder.
2. T2 `SELECT … FOR NO KEY UPDATE` üzerinde bloke olur. Kilit serbest kalınca PostgreSQL
   READ COMMITTED altında satırın **güncel** sürümünü yeniden okur, `RESOLVED` görür ve
   idempotent no-op yoluna girer.
3. Sonuç: tek bir geçiş, tek bir `resolvedAt`, **ilk** çözüm zamanı korunur.

Bu davranış testle kanıtlanmıştır: 8 paralel resolve çağrısı → 8 adet
`select … for no key update` → **tam olarak 1 adet `update sos_messages`**, ve sekiz
çağrının tamamı aynı `resolvedAt` değerini gözlemler.

**Zaman damgası hassasiyeti:** `resolvedAt`, PostgreSQL'in sakladığı hassasiyete uyması için
`Instant.now().truncatedTo(ChronoUnit.MICROS)` ile üretilir. Aksi hâlde geçişi yapan çağrı
nanosaniyeli bellek-içi değeri, sonraki idempotent çağrılar ise mikrosaniyeye yuvarlanmış
veritabanı değerini döndürür ve "her resolve çağrısı aynı `resolvedAt`'i döner" garantisi
yalnızca yaklaşık olarak sağlanırdı.

## 12. Optimistic locking / `@Version` kararı

**`@Version` kullanılmamaktadır. Bu bilinçli bir karardır.**

Gerekçe:

- Resolve operasyonu sözleşme gereği **idempotenttir** ve tekrar eden çağrılarda `200`
  dönmelidir. `@Version` eklenseydi, eşzamanlı iki resolve çağrısından biri
  `OptimisticLockingFailureException` ile başarısız olurdu ve istemciye `409`/`500`
  dönerdi — yani kasıtlı olarak idempotent tanımlanmış bir operasyon için **gereksiz bir
  hata** üretilmiş olurdu.
- Optimistic locking, "kaybolan güncelleme"nin veri kaybı anlamına geldiği senaryolarda
  değerlidir. Burada `RESOLVED` **terminal** bir durumdur ve reopen yoktur; iki eşzamanlı
  resolve'un "çakışması" mantıksal olarak zararsızdır — ikisi de aynı hedef durumu ister.
- Belirlenimciliğe (`resolvedAt`'in hangi değerde kalacağına) ihtiyaç vardı ve bunu
  optimistic locking değil, **pessimistic satır kilidi** sağlar: ikinci çağrı güncel satırı
  görüp no-op'a düşer, böylece **ilk** `resolvedAt` korunur. `@Version` ile ikinci çağrı
  hata alır, kilit ile ise doğru ve sessiz sonucu verir.

Kısacası `@Version` bu operasyonda doğruluğu artırmaz, aksine idempotentlik sözleşmesini
bozardı. Entity'de gelecekte gerçek anlamda çakışan (birbirinden farklı hedef durumlara
giden) alan güncellemeleri ortaya çıkarsa bu karar yeniden değerlendirilmelidir.

---

## 13. Migration stratejisi

`V6__add_sos_lifecycle.sql` — forward-only.

Sıra:

1. `status`, `resolved_at`, `updated_at` kolonları **önce nullable** eklenir; böylece mevcut
   satırlar NOT NULL ihlali nedeniyle reddedilmez.
2. Mevcut veri deterministik olarak doldurulur:
   - `status = 'ACTIVE'`
   - `updated_at = received_at`
3. Backfill tamamlandıktan **sonra** `DEFAULT` + `NOT NULL` uygulanır.
4. `CHECK` kısıtları eklenir:
   - `chk_sos_messages_status`: `status IN ('ACTIVE','RESOLVED')`
   - `chk_sos_messages_resolved_at`: `RESOLVED` ⇒ `resolved_at` dolu, `ACTIVE` ⇒ `resolved_at` null
5. Aktif operasyon sorguları için indeksler: `(status, received_at DESC)` ve
   `(status, province_code)`. Ayrıca tek başına bir `(status)` indeksi **oluşturulmaz**:
   `(status)` bu bileşik indeksin strict prefix'idir, dolayısıyla PostgreSQL yalnızca
   `status` üzerinden filtreleyen sorguları da bileşik indeksten karşılayabilir. Ayrı bir
   indeks yalnızca INSERT yolunda gereksiz yazma maliyeti yaratırdı (üstelik `status` yalnızca
   iki değer aldığı için planlayıcı tek kolonlu indeksi çoğu zaman zaten seçmez).

### Uyumluluk gerekçesi

- **Hiçbir satır kaybolmaz.** Yalnızca `ADD COLUMN` / `UPDATE` / kısıt ekleme yapılır;
  `DELETE` veya tablo yeniden oluşturma yoktur.
- **Deterministik durum.** V5 şeması hiçbir çözüm/kapanış bilgisi taşımaz, dolayısıyla
  `ACTIVE` dışında bir strateji seçmeyi destekleyecek veri yoktur. Bu nedenle tüm eski
  kayıtlar açık operasyonel olay kabul edilir — bu, arama-kurtarma bağlamında da güvenli
  yöndeki varsayımdır (bir olayı yanlışlıkla kapalı saymaktansa açık saymak yeğdir).
- **Enum temsili.** `status`, entity tarafında `@Enumerated(EnumType.STRING)`, veritabanında
  `VARCHAR(20)` + `CHECK` olarak tutulur. Native PostgreSQL `ENUM` tipi bilinçli olarak
  kullanılmamıştır: yeni bir durum eklemek `ALTER TYPE` gerektirir, `VARCHAR` + `CHECK` ise
  düz bir migration ile güncellenebilir ve `spring.jpa.hibernate.ddl-auto=validate` ile
  sorunsuz doğrulanır.
- **Mevcut zaman damgaları korunmuştur.** `created_at` ve `received_at` alanlarının anlamı
  değişmemiştir ve entity'de `updatable = false` olarak kalmıştır; yaşam döngüsü
  güncellemeleri yalnızca yeni `updated_at` alanını kullanır. Mevcut anlamlı bir zaman
  damgası **değiştirilmemiş veya yeniden kullanılmamıştır**.
- **Locationless desteği korunur.** `V5`'in `latitude`/`longitude` nullable yapısı
  değiştirilmemiştir.

Doğrulama: `SosLifecycleMigrationIntegrationTest` hem temiz veritabanı (BE2-015) hem de
V5→V6 yükseltme (BE2-016) senaryolarını gerçek PostgreSQL container'ı üzerinde çalıştırır ve
yükseltme sonrasında migration öncesi satırların tüm alanlarını birebir karşılaştırır.

---

## 14. Bilinen sınırlamalar

- **Reopen yoktur.** `RESOLVED -> ACTIVE` desteklenmez. Yanlışlıkla çözülmüş bir olay için
  MVP'de düzeltme yolu yoktur; gerekirse ayrı bir görev olarak denetim izli (audit trail)
  bir reopen tasarlanmalıdır.
- **Çözen kullanıcı kaydedilmez.** `resolvedAt` vardır ama `resolvedBy` yoktur; MVP'de
  kimlik doğrulama/yetkilendirme katmanı bulunmamaktadır.
- **Resolve endpoint'i yetkilendirilmemiştir.** `messageId`'yi bilen herkes bir olayı
  kapatabilir. Kimlik doğrulama ayrı bir görevin konusudur.
- **Denetim geçmişi yoktur.** Yalnızca son durum ve `updatedAt` saklanır; geçiş geçmişi
  tutulmaz.
- **Sayfalama yoktur.** `GET /api/sos` filtrelenmiş tüm sonuçları tek seferde döndürür.
  Veri hacmi büyüdüğünde `Pageable` eklenmelidir; `JpaSpecificationExecutor` bunu doğrudan
  destekler.
- **Otomatik kapanma yoktur.** Olaylar zaman aşımıyla veya `SosType.SAFE` mesajıyla
  kendiliğinden `RESOLVED` olmaz; kapanış yalnızca açık resolve çağrısıyla gerçekleşir.
- **Pessimistic kilit tek instance varsayımı gerektirmez** ancak yoğun eşzamanlı resolve
  yükünde aynı satır üzerinde serileşme yaratır. Olay başına resolve çağrısı doğal olarak
  düşük hacimli olduğundan MVP için uygundur.
- **İl yoğunluk eşikleri sabittir** (`10` / `3`); yapılandırılabilir değildir.
- **Operasyon paneli (`/panel/sos`) durum kolonu göstermez.** Panel şablonları bu görevde
  bilinçli olarak değiştirilmemiştir (frontend kapsam dışı); durum bilgisi API üzerinden
  erişilebilir durumdadır.
