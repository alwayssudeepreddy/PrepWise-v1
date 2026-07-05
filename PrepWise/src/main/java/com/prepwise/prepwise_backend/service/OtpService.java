package com.prepwise.prepwise_backend.service;

import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import com.prepwise.prepwise_backend.entity.User;

@Service
public class OtpService {

    private final SecureRandom random = new SecureRandom();

    public String generateOtp() {
        int code = 100000 + random.nextInt(900000);
        return String.valueOf(code);
    }

    public boolean isOtpValid(User user, String otp) {
        if (user.getOtpCode() == null || user.getOtpExpiryTime() == null) {
            return false;
        }
        return user.getOtpCode().equals(otp) && LocalDateTime.now().isBefore(user.getOtpExpiryTime());
    }
}
