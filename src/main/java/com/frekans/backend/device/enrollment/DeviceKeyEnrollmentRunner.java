package com.frekans.backend.device.enrollment;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.service.DeviceKeyRegistrationService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "relqor.enrollment.enabled",
        havingValue = "true"
)
public class DeviceKeyEnrollmentRunner
        implements ApplicationRunner {

    private final DeviceKeyRegistrationService registrationService;

    private final String deviceId;
    private final String publicKeyBase64;

    public DeviceKeyEnrollmentRunner(
            DeviceKeyRegistrationService registrationService,
            @Value("${relqor.enrollment.device-id}") String deviceId,
            @Value("${relqor.enrollment.public-key}") String publicKeyBase64
    ) {
        this.registrationService = registrationService;
        this.deviceId = deviceId;
        this.publicKeyBase64 = publicKeyBase64;
    }

    @Override
    public void run(ApplicationArguments args) {

        DeviceKey key =
                registrationService.register(
                        deviceId,
                        publicKeyBase64
                );

        System.out.println();
        System.out.println("======================================");
        System.out.println("RELQOR DEVICE ENROLLMENT SUCCESS");
        System.out.println("deviceId    : " + key.getDeviceId());
        System.out.println("keyVersion  : " + key.getKeyVersion());
        System.out.println("status      : " + key.getStatus());
        System.out.println("fingerprint : " + key.getPublicKeyFingerprint());
        System.out.println("======================================");
        System.out.println();
    }
}