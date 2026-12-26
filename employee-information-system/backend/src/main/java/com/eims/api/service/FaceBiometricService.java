package com.eims.api.service;

import com.eims.api.entity.EmployeeFaceTemplate;
import com.eims.api.repository.EmployeeFaceTemplateRepository;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

@Service
public class FaceBiometricService {
    private static final int DESCRIPTOR_SIZE = 128;
    private static final int NONCE_SIZE = 12;
    private static final int GCM_TAG_BITS = 128;
    private final EmployeeFaceTemplateRepository templateRepo;
    private final String encryptionSecret;
    private final double matchThreshold;
    private final SecureRandom secureRandom = new SecureRandom();

    public FaceBiometricService(
            EmployeeFaceTemplateRepository templateRepo,
            @Value("${eis.security.face-encryption-key:}") String encryptionSecret,
            @Value("${eis.security.face-match-threshold:0.55}") double matchThreshold) {
        this.templateRepo = templateRepo;
        this.encryptionSecret = encryptionSecret == null ? "" : encryptionSecret.trim();
        this.matchThreshold = Math.max(0.35, Math.min(0.75, matchThreshold));
    }

    @Transactional
    public void enroll(Integer employeeId, List<Double> descriptor, String actor) {
        byte[] plain = encodeDescriptor(descriptor);
        for (EmployeeFaceTemplate existing : templateRepo.findAll()) {
            if (!existing.getEmployeeId().equals(employeeId)
                    && distance(plain, decrypt(existing.getEncryptedDescriptor())) <= matchThreshold) {
                throw new IllegalArgumentException("This face is already enrolled for another employee. Each employee must register their own face.");
            }
        }
        EmployeeFaceTemplate template = templateRepo.findById(employeeId).orElseGet(EmployeeFaceTemplate::new);
        template.setEmployeeId(employeeId);
        template.setEncryptedDescriptor(encrypt(plain));
        template.setConsentAt(Instant.now());
        template.setEnrolledBy(actor);
        template.setUpdatedAt(Instant.now());
        templateRepo.save(template);
    }

    @Transactional
    public void delete(Integer employeeId) {
        templateRepo.deleteById(employeeId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean matches(Integer employeeId, List<Double> candidate) {
        byte[] candidateBytes = encodeDescriptor(candidate);
        EmployeeFaceTemplate template = templateRepo.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Face verification is not enrolled for this employee. Contact HR."));
        Instant now = Instant.now();
        if (template.getResetLockedUntil() != null && template.getResetLockedUntil().isAfter(now)) {
            throw new IllegalArgumentException("Too many face verification attempts. Try again after 15 minutes or contact HR.");
        }
        ByteBuffer stored = ByteBuffer.wrap(decrypt(template.getEncryptedDescriptor()));
        byte[] storedBytes = new byte[stored.remaining()];
        stored.get(storedBytes);
        boolean match = distance(candidateBytes, storedBytes) <= matchThreshold;
        if (match) {
            template.setFailedAttempts(0);
            template.setResetLockedUntil(null);
        } else {
            int attempts = template.getFailedAttempts() + 1;
            template.setFailedAttempts(attempts >= 5 ? 0 : attempts);
            if (attempts >= 5) template.setResetLockedUntil(now.plus(15, ChronoUnit.MINUTES));
        }
        templateRepo.save(template);
        return match;
    }

    private double distance(byte[] first, byte[] second) {
        if (first.length != second.length || first.length != DESCRIPTOR_SIZE * Float.BYTES) {
            throw new IllegalStateException("Stored face template has an unexpected format.");
        }
        ByteBuffer a = ByteBuffer.wrap(first);
        ByteBuffer b = ByteBuffer.wrap(second);
        double squaredDistance = 0;
        while (a.hasRemaining()) {
            double diff = a.getFloat() - b.getFloat();
            squaredDistance += diff * diff;
        }
        return Math.sqrt(squaredDistance);
    }

    private byte[] encodeDescriptor(List<Double> descriptor) {
        if (descriptor == null || descriptor.size() != DESCRIPTOR_SIZE) {
            throw new IllegalArgumentException("A valid face capture is required.");
        }
        ByteBuffer buffer = ByteBuffer.allocate(DESCRIPTOR_SIZE * Float.BYTES);
        for (Double value : descriptor) {
            if (value == null || !Double.isFinite(value) || value < -2 || value > 2) {
                throw new IllegalArgumentException("Face capture is invalid. Please capture again.");
            }
            buffer.putFloat(value.floatValue());
        }
        return buffer.array();
    }

    private byte[] encrypt(byte[] plain) {
        SecretKeySpec key = secretKey();
        try {
            byte[] nonce = new byte[NONCE_SIZE];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] encrypted = cipher.doFinal(plain);
            return ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not protect the employee face template.", ex);
        }
    }

    private byte[] decrypt(byte[] encrypted) {
        SecretKeySpec key = secretKey();
        try {
            if (encrypted == null || encrypted.length <= NONCE_SIZE) throw new IllegalStateException("Stored face template is invalid.");
            ByteBuffer buffer = ByteBuffer.wrap(encrypted);
            byte[] nonce = new byte[NONCE_SIZE];
            buffer.get(nonce);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, nonce));
            return cipher.doFinal(ciphertext);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read the employee face template. Check EIS_FACE_ENCRYPTION_KEY.", ex);
        }
    }

    private SecretKeySpec secretKey() {
        if (encryptionSecret.length() < 32) {
            throw new IllegalStateException("Set EIS_FACE_ENCRYPTION_KEY to a private value of at least 32 characters before using face verification.");
        }
        try {
            byte[] key = MessageDigest.getInstance("SHA-256").digest(encryptionSecret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(key, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create the face-template encryption key.", ex);
        }
    }
}
