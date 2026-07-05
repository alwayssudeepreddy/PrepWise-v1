package com.prepwise.prepwise_backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    public void sendOtpEmail(String email, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("PrepWise - Password Reset OTP");
        message.setText("Hello,\n\nYou have requested to reset your password. Use the following 6-digit OTP code to complete the process:\n\n" 
                        + otp + "\n\nThis OTP will expire in 5 minutes.\n\nBest regards,\nPrepWise Team");
        mailSender.send(message);
    }
}
