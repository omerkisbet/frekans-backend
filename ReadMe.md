# Frekans Backend

Frekans, afet ve iletişim kesintisi senaryolarında SOS mesajlarının cihazlar arasında relay edilerek uygun bir noktadan backend'e ulaştırılmasını hedefleyen NextRelay projesidir.

Bu repository, **Frekans Backend** servisinin kaynak kodunu içerir.

> Bu README yeni backend geliştiricilerinin projeyi güvenli ve tutarlı şekilde ayağa kaldırabilmesi ve katkı verebilmesi için hazırlanmıştır.

---

## 1. Güncel Teknoloji Yığını

- **Java 21**
- **Spring Boot 4.1.0**
- **Spring Web / REST**
- **Spring Data JPA**
- **PostgreSQL**
- **Flyway**
- **Spring Boot Actuator**
- **Maven**
- **Docker / Docker Compose**

### Mimari yaklaşım

Proje şu aşamada **MVP monolith** olarak tutulmaktadır.

Şimdilik projeye aşağıdaki teknolojileri eklemeyin:

- Kafka
- Redis
- Kubernetes
- Mikroservis ayrıştırması

Yeni bir altyapı bileşeni eklenmesi gerekiyorsa önce proje sorumlusu ile görüşülmelidir.

---

## 2. Backend'in Sorumluluğu

Backend'in temel görevleri:

1. Android istemcilerinden gelen SOS mesajlarını kabul etmek.
2. `messageId` üzerinden duplicate kayıt oluşmasını engellemek.
3. SOS verisini PostgreSQL üzerinde saklamak.
4. Operasyon paneli ve harita için gerekli verileri sağlamak.
5. İstemcilerin gönderdiği verileri doğrulamak.
6. Relay katmanından gelen mesajların backend tarafında idempotent şekilde işlenmesini sağlamak.

> Android tarafındaki Nearby/relay algoritması bu repository'nin sorumluluğunda değildir.

---

## 3. Gereksinimler

Projeyi çalıştırmadan önce makinenizde:

- JDK 21
- Git
- Docker Desktop veya Docker Engine
- Maven veya Maven Wrapper
- IntelliJ IDEA / VS Code / Eclipse

bulunmalıdır.

Kontrol:

```bash
java -version
git --version
docker --version
docker compose version
```

Java sürümü **21** olmalıdır.

---

## 4. Repository'yi Klonlama

```bash
git clone <REPOSITORY_URL>
cd <BACKEND_REPOSITORY_FOLDER>
```

Ana branch üzerinde doğrudan geliştirme yapmayın.

Yeni görev için:

```bash
git checkout main
git pull origin main
git checkout -b feature/<task-name>
```

Örnek:

```bash
git checkout -b feature/backend-locationless-sos
```

---

## 5. PostgreSQL'i Başlatma

Repository içindeki Docker Compose yapılandırmasını kullanın:

```bash
docker compose up -d
```

Durumu kontrol edin:

```bash
docker compose ps
```

Geliştirme ortamında PostgreSQL host portu mevcut yapılandırmada:

```text
localhost:5433
```

Credential veya port bilgilerini kaynak koda hard-code etmeyin.

---

## 6. Environment / Configuration

Gerçek şifre, token ve credential bilgileri repository'ye commit edilmemelidir.

Örnek yaklaşım:

```properties
spring.datasource.url=${DB_URL}
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
```

Örnek local değerler:

```env
DB_URL=jdbc:postgresql://localhost:5433/frekans
DB_USERNAME=postgres
DB_PASSWORD=your_local_password
```

Commit edilmemesi gerekenler:

- `.env`
- gerçek database password'leri
- API key'ler
- JWT secret'ları
- private key'ler
- production credential dosyaları
- kişisel erişim token'ları

---

## 7. Backend'i Çalıştırma

### Windows

```powershell
.\mvnw.cmd spring-boot:run
```

### Linux / macOS

```bash
./mvnw spring-boot:run
```

Sistem Maven'i kullanılıyorsa:

```bash
mvn spring-boot:run
```

Başlatma sırasında Flyway migration'ları otomatik uygulanır.

Health kontrolü:

```text
GET http://localhost:<PORT>/actuator/health
```

Beklenen temel cevap:

```json
{
  "status": "UP"
}
```

---

## 8. Veritabanı Migration Kuralları

Schema değişiklikleri **Flyway migration** ile yapılmalıdır.

Yeni schema değişikliği gerekiyorsa yeni migration oluşturun.

Örnek:

```text
V5__allow_locationless_sos.sql
```

Kurallar:

- Uygulanmış migration'ı silmeyin.
- Eski migration'ın içeriğini değiştirmeyin.
- Manuel production schema değişikliği yapmayın.
- JPA entity değişikliğini gerekli migration ile birlikte yapın.

---

## 9. Güncel SOS Veri Modeli

| Alan | Açıklama |
|---|---|
| `messageId` | SOS'un benzersiz UUID/idempotency anahtarı |
| `originDeviceId` | SOS'u oluşturan cihaz |
| `type` | SOS tipi |
| `latitude` | Enlem |
| `longitude` | Boylam |
| `peopleCount` | Etkilenen kişi sayısı |
| `batteryLevel` | Cihaz batarya seviyesi |
| `note` | Opsiyonel kullanıcı notu |
| `createdAt` | SOS'un istemcide oluşturulma zamanı |
| `receivedAt` | Backend'e ulaşma zamanı |
| `provinceCode` | Tespit edilebiliyorsa 1–81 il kodu |

`messageId`, aynı SOS relay nedeniyle backend'e birden fazla kez ulaşsa bile duplicate kayıt oluşmasını engelleyen kritik alandır.

---

## 10. Mevcut Temel Endpoint'ler

### SOS

```http
POST /api/sos
GET  /api/sos
GET  /api/sos/{messageId}
```

### Harita

```http
GET /api/map/provinces
GET /api/map/sos
```

### Operasyon Paneli

```http
GET /panel/sos
GET /panel/map
```

### Health

```http
GET /actuator/health
```

Endpoint contract'larında breaking change yapmadan önce proje sorumlusu ile görüşün.

---

## 11. Android ↔ Backend İlişkisi

Android uygulaması şu temel bileşenleri kullanır:

- Kotlin
- Jetpack Compose
- Room
- WorkManager
- Retrofit / Gson
- Fused Location
- Nearby Connections

Temel ayrım:

```text
Android / Relay Layer
        |
        | HTTP
        v
Frekans Backend
        |
        v
PostgreSQL
```

Backend koduna Android relay algoritması taşınmamalıdır.

---

## 12. Konumsuz SOS Desteği

Android uygulaması konum alınamadığı durumlarda da SOS oluşturup saklayabilmektedir.

Backend tarafının aşağıdaki durumu desteklemesi hedeflenmektedir:

```json
{
  "messageId": "UUID",
  "originDeviceId": "device-id",
  "type": "SOS",
  "latitude": null,
  "longitude": null
}
```

Kurallar:

- `latitude` ve `longitude` olmadan SOS kabul edilebilmelidir.
- Province resolver yalnızca **iki koordinat da mevcutsa** çalışmalıdır.
- Konum yoksa `provinceCode = null` kalmalıdır.
- `messageId` idempotency davranışı korunmalıdır.
- Mevcut koordinatlı SOS davranışı bozulmamalıdır.

Bu değişiklikte DTO, validation, service, JPA entity, migration ve test katmanları birlikte değerlendirilmelidir.

---

## 13. Kodlama Kuralları

Genel akış:

```text
Controller
    |
    v
Service
    |
    v
Repository
    |
    v
PostgreSQL
```

### Controller
- HTTP request/response
- Request validation
- Uygun HTTP status code

### Service
- Business logic
- Idempotency
- Province resolution
- Entity/DTO dönüşümleri

### Repository
- Persistence işlemleri
- JPA sorguları

Business logic'i Controller içine taşımayın.

---

## 14. Git Workflow

`main` branch doğrudan geliştirme branch'i değildir.

```text
main
  ^
  |
Pull Request
  ^
  |
feature/<task-name>
```

Yeni görev:

```bash
git checkout main
git pull origin main
git checkout -b feature/<task-name>
```

Commit:

```bash
git add .
git commit -m "Add locationless SOS support"
```

Push:

```bash
git push -u origin feature/<task-name>
```

Ardından GitHub üzerinden Pull Request açın.

---

## 15. Pull Request Kuralları

PR açmadan önce:

- Proje compile olmalı.
- Testler geçmeli.
- Migration gerekiyorsa eklenmiş olmalı.
- Secret/credential commit edilmemiş olmalı.
- Debug amaçlı kod bırakılmamalı.
- Gereksiz dependency eklenmemeli.
- Mevcut API davranışı kontrol edilmeli.

Önerilen PR açıklaması:

```markdown
## What changed?
Kısa açıklama.

## Why?
Değişikliğin amacı.

## How was it tested?
Yapılan testler.

## Database changes
Migration var mı?

## Breaking changes
Var / Yok
```

---

## 16. Test

SOS geliştirmelerinde en az şu senaryolar düşünülmelidir:

```text
✓ Normal koordinatlı SOS
✓ Konumsuz SOS
✓ Aynı messageId'nin tekrar gönderilmesi
✓ Eksik zorunlu alan
✓ Geçersiz veri
✓ Province resolve edilen SOS
✓ Province resolve edilemeyen SOS
```

Yeni özellik mevcut davranışları bozmamalıdır.

---

## 17. Güvenlik Kuralları

Repository'ye yüklemeyin:

```text
.env
*.pem
*.key
credentials.json
service-account*.json
production secrets
gerçek veri içeren database dump'ları
```

Ayrıca:

- Production erişim bilgilerini paylaşmayın.
- Secret değerlerini kaynak kod içinde tanımlamayın.
- Backend loglarına password/token yazdırmayın.
- Bir credential yanlışlıkla commit edilirse secret rotate edilmelidir.

---

## 18. Mimari Değişiklik Sınırları

Şu alanlarda bağımsız mimari değişiklik yapmayın:

- SOS protocol/contract
- `messageId` yapısı
- Relay protocol
- Authentication yaklaşımı
- Database teknolojisi
- Yeni infrastructure servisi
- API endpoint isimleri
- Android-backend contract
- Deployment mimarisi

---

## 19. İlk Katılım Checklist'i

- [ ] Repository erişimini aldım.
- [ ] Repository'yi clone ettim.
- [ ] Java 21 kurulumunu doğruladım.
- [ ] Docker çalışıyor.
- [ ] PostgreSQL container'ı ayağa kalktı.
- [ ] Backend local olarak başladı.
- [ ] `/actuator/health` sonucu `UP`.
- [ ] Flyway migration'ları başarıyla çalıştı.
- [ ] Mevcut SOS endpointlerini inceledim.
- [ ] `main` yerine feature branch açtım.
- [ ] İlgili kod akışını okumadan değişiklik yapmadım.

---

## 20. İlk Görev Örneği

Branch:

```text
feature/backend-locationless-sos
```

### Amaç

Backend'in latitude/longitude bulunmayan SOS mesajlarını da kabul edebilmesi.

### Beklenen çalışma

- DTO validation güncellemesi
- JPA/schema uyumluluğu
- Gerekliyse Flyway migration
- Service logic güncellemesi
- Province resolver guard
- Regression kontrolü
- Unit/integration testler
- Pull Request

### Acceptance Criteria

- [ ] `latitude=null` ve `longitude=null` SOS kaydedilebiliyor.
- [ ] Koordinatlar varsa mevcut davranış devam ediyor.
- [ ] Province resolver yalnızca iki koordinat varsa çalışıyor.
- [ ] Konumsuz SOS için `provinceCode` null kalıyor.
- [ ] Aynı `messageId` duplicate kayıt oluşturmuyor.
- [ ] Mevcut testler geçiyor.
- [ ] Yeni senaryolar için test eklendi.
- [ ] `main` branch'e doğrudan push yapılmadı.

---

## 21. Sorun Yaşandığında

Önce:

```bash
docker compose ps
docker compose logs
java -version
git status
```

kontrollerini yapın.

Backend loglarında özellikle:

- PostgreSQL connection
- Flyway migration
- port conflict
- environment variable
- validation

hatalarını kontrol edin.

Problem mimari veya API contract ile ilgiliyse tahminde bulunup contract'ı değiştirmek yerine proje sorumlusu ile görüşün.

---

# Frekans Backend Development Principles

**Keep the protocol stable.**

**Keep the backend simple.**

**Make changes through migrations.**

**Never commit secrets.**

**Work through feature branches and Pull Requests.**

**Preserve SOS idempotency.**
