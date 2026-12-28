package com.clbms.config;
import java.security.*;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.security.crypto.password.PasswordEncoder;
public class DjangoPasswordEncoder implements PasswordEncoder {
  public String encode(CharSequence raw) {
    byte[] b = new byte[16]; new SecureRandom().nextBytes(b);
    String salt = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    return "pbkdf2_sha256$1000000$" + salt + "$" + hash(raw, salt, 1_000_000);
  }
  public boolean matches(CharSequence raw, String stored) {
    String[] p = stored.split("\\$");
    return p.length == 4 && p[0].equals("pbkdf2_sha256")
        && MessageDigest.isEqual(hash(raw, p[2], Integer.parseInt(p[1])).getBytes(), p[3].getBytes());
  }
  private String hash(CharSequence raw, String salt, int rounds) {
    try {
      var spec = new PBEKeySpec(raw.toString().toCharArray(), salt.getBytes(), rounds, 256);
      return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
    } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
  }
}
