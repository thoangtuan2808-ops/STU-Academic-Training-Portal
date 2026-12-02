package vn.edu.stu.portal.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.AppConfig;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.Key;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JWT issuance and verification supporting HS256 (default) and RS256 (when PEM keys are configured).
 * Embeds maTaiKhoan, roles[], permissions[], maKhoa, feeLocked, scope, issuedAt, idleExpiry, absoluteExpiry (8h).
 */
public class JwtService {

    private static final Logger LOG = LoggerFactory.getLogger(JwtService.class);
    private static volatile JwtService instance;

    private final SignatureAlgorithm algorithm;
    private final Key signingKey;
    private final Key verificationKey;
    private final String issuer;
    private final int idleSvMinutes;
    private final int idleStaffMinutes;
    private final int absoluteHours;

    public static final class IssuedToken {
        private final String token;
        private final String jti;
        private final int idleTimeoutMinutes;
        private final int absoluteTimeoutHours;
        private final long issuedAtEpochSec;
        private final long idleExpiryEpochSec;
        private final long absoluteExpiryEpochSec;

        public IssuedToken(String token, String jti, int idleTimeoutMinutes, int absoluteTimeoutHours,
                           long issuedAtEpochSec, long idleExpiryEpochSec, long absoluteExpiryEpochSec) {
            this.token = token;
            this.jti = jti;
            this.idleTimeoutMinutes = idleTimeoutMinutes;
            this.absoluteTimeoutHours = absoluteTimeoutHours;
            this.issuedAtEpochSec = issuedAtEpochSec;
            this.idleExpiryEpochSec = idleExpiryEpochSec;
            this.absoluteExpiryEpochSec = absoluteExpiryEpochSec;
        }

        public String getToken() { return token; }
        public String getJti() { return jti; }
        public int getIdleTimeoutMinutes() { return idleTimeoutMinutes; }
        public int getAbsoluteTimeoutHours() { return absoluteTimeoutHours; }
        public long getIssuedAtEpochSec() { return issuedAtEpochSec; }
        public long getIdleExpiryEpochSec() { return idleExpiryEpochSec; }
        public long getAbsoluteExpiryEpochSec() { return absoluteExpiryEpochSec; }
    }

    public static final class ParsedToken {
        private final String jti;
        private final String maTaiKhoan;
        private final List<String> roles;
        private final List<String> permissions;
        private final String maKhoa;
        private final boolean feeLocked;
        private final String scope;
        private final int idleTimeoutMinutes;
        private final long issuedAtEpochSec;
        private final long idleExpiryEpochSec;
        private final long absoluteExpiryEpochSec;

        public ParsedToken(String jti, String maTaiKhoan, List<String> roles, List<String> permissions,
                           String maKhoa, boolean feeLocked, String scope, int idleTimeoutMinutes,
                           long issuedAtEpochSec, long idleExpiryEpochSec, long absoluteExpiryEpochSec) {
            this.jti = jti;
            this.maTaiKhoan = maTaiKhoan;
            this.roles = roles;
            this.permissions = permissions;
            this.maKhoa = maKhoa;
            this.feeLocked = feeLocked;
            this.scope = scope;
            this.idleTimeoutMinutes = idleTimeoutMinutes;
            this.issuedAtEpochSec = issuedAtEpochSec;
            this.idleExpiryEpochSec = idleExpiryEpochSec;
            this.absoluteExpiryEpochSec = absoluteExpiryEpochSec;
        }

        public String getJti() { return jti; }
        public String getMaTaiKhoan() { return maTaiKhoan; }
        public List<String> getRoles() { return roles; }
        public List<String> getPermissions() { return permissions; }
        public String getMaKhoa() { return maKhoa; }
        public boolean isFeeLocked() { return feeLocked; }
        public String getScope() { return scope; }
        public int getIdleTimeoutMinutes() { return idleTimeoutMinutes; }
        public long getIssuedAtEpochSec() { return issuedAtEpochSec; }
        public long getIdleExpiryEpochSec() { return idleExpiryEpochSec; }
        public long getAbsoluteExpiryEpochSec() { return absoluteExpiryEpochSec; }
    }

    public JwtService(AppConfig cfg) {
        this.issuer = cfg.getJwtIssuer();
        this.idleSvMinutes = cfg.getIdleTimeoutSvMinutes();
        this.idleStaffMinutes = cfg.getIdleTimeoutStaffMinutes();
        this.absoluteHours = cfg.getAbsoluteTimeoutHours();

        String alg = cfg.getJwtAlgorithm();
        String privPath = cfg.getJwtPrivateKeyPath();
        String pubPath = cfg.getJwtPublicKeyPath();

        if ("RS256".equalsIgnoreCase(alg) && !privPath.isBlank() && !pubPath.isBlank()) {
            try {
                this.signingKey = loadRsaPrivateKey(privPath);
                this.verificationKey = loadRsaPublicKey(pubPath);
                this.algorithm = SignatureAlgorithm.RS256;
                LOG.info("JwtService initialized with RS256 asymmetric keys.");
            } catch (Exception e) {
                throw new IllegalStateException("Failed to load RS256 PEM keys", e);
            }
        } else {
            SecretKey key = deriveHmacKey(cfg.getJwtSecret());
            this.signingKey = key;
            this.verificationKey = key;
            this.algorithm = SignatureAlgorithm.HS256;
            LOG.info("JwtService initialized with HS256 secret key.");
        }
    }

    public static JwtService getInstance() {
        if (instance == null) {
            synchronized (JwtService.class) {
                if (instance == null) {
                    instance = new JwtService(AppConfig.getInstance());
                }
            }
        }
        return instance;
    }

    public IssuedToken issueToken(String maTaiKhoan, List<String> roles, List<String> permissions,
                                  String maKhoa, boolean feeLocked, String scope) {
        boolean isStudentOnly = roles != null && roles.size() == 1 && roles.contains("ROLE_SINHVIEN");
        int idleMin = isStudentOnly ? idleSvMinutes : idleStaffMinutes;

        Instant now = Instant.now();
        long iatSec = now.getEpochSecond();
        long idleExpSec = iatSec + (idleMin * 60L);
        long absExpSec = iatSec + (absoluteHours * 3600L);
        String jti = UUID.randomUUID().toString();

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("maTaiKhoan", maTaiKhoan);
        claims.put("roles", roles == null ? List.of() : roles);
        claims.put("permissions", permissions == null ? List.of() : permissions);
        claims.put("maKhoa", maKhoa);
        claims.put("feeLocked", feeLocked);
        claims.put("scope", scope == null ? (feeLocked ? "FINANCE_ONLY" : "FULL") : scope);
        claims.put("issuedAt", iatSec);
        claims.put("idleTimeoutMinutes", idleMin);
        claims.put("idleExpiry", idleExpSec);
        claims.put("absoluteExpiry", absExpSec);

        String jwt = Jwts.builder()
                .setId(jti)
                .setIssuer(issuer)
                .setSubject(maTaiKhoan)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(Instant.ofEpochSecond(absExpSec)))
                .addClaims(claims)
                .signWith(signingKey, algorithm)
                .compact();

        return new IssuedToken(jwt, jti, idleMin, absoluteHours, iatSec, idleExpSec, absExpSec);
    }

    public ParsedToken parseAndVerify(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_AUTH_007);
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(verificationKey)
                    .build()
                    .parseClaimsJws(rawToken.trim())
                    .getBody();

            String jti = claims.getId();
            String maTaiKhoan = claims.get("maTaiKhoan", String.class);
            if (maTaiKhoan == null || maTaiKhoan.isBlank()) {
                maTaiKhoan = claims.getSubject();
            }
            if (maTaiKhoan == null || maTaiKhoan.isBlank()) {
                throw AppException.of(ErrorCodes.ERR_AUTH_007);
            }

            List<String> roles = toStringList(claims.get("roles"));
            List<String> permissions = toStringList(claims.get("permissions"));
            String maKhoa = claims.get("maKhoa", String.class);
            boolean feeLocked = Boolean.TRUE.equals(claims.get("feeLocked", Boolean.class));
            String scope = claims.get("scope", String.class);
            if (scope == null) {
                scope = feeLocked ? "FINANCE_ONLY" : "FULL";
            }

            long iatSec = toLong(claims.get("issuedAt"),
                    claims.getIssuedAt() != null ? claims.getIssuedAt().toInstant().getEpochSecond() : 0L);
            long absExpSec = toLong(claims.get("absoluteExpiry"),
                    claims.getExpiration() != null ? claims.getExpiration().toInstant().getEpochSecond() : 0L);
            int idleMin = (int) toLong(claims.get("idleTimeoutMinutes"),
                    (roles.size() == 1 && roles.contains("ROLE_SINHVIEN")) ? idleSvMinutes : idleStaffMinutes);
            long idleExpSec = toLong(claims.get("idleExpiry"), iatSec + idleMin * 60L);

            long nowSec = Instant.now().getEpochSecond();
            if (absExpSec > 0 && nowSec > absExpSec) {
                throw AppException.of(ErrorCodes.ERR_AUTH_007, "Phiên làm việc đã quá thời hạn tối đa 8 giờ. Vui lòng đăng nhập lại.");
            }

            return new ParsedToken(jti, maTaiKhoan, roles, permissions, maKhoa, feeLocked,
                    scope, idleMin, iatSec, idleExpSec, absExpSec);
        } catch (ExpiredJwtException e) {
            throw AppException.of(ErrorCodes.ERR_AUTH_007);
        } catch (JwtException | IllegalArgumentException e) {
            throw AppException.of(ErrorCodes.ERR_AUTH_007, "Token xác thực không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.");
        }
    }

    private static SecretKey deriveHmacKey(String secret) {
        byte[] raw = secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length < 32) {
            try {
                raw = MessageDigest.getInstance("SHA-256").digest(raw);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        return Keys.hmacShaKeyFor(raw);
    }

    private static PrivateKey loadRsaPrivateKey(String path) throws Exception {
        String pem = Files.readString(Paths.get(path), StandardCharsets.UTF_8)
                .replaceAll("-----BEGIN (.*)-----", "")
                .replaceAll("-----END (.*)-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static PublicKey loadRsaPublicKey(String path) throws Exception {
        String pem = Files.readString(Paths.get(path), StandardCharsets.UTF_8)
                .replaceAll("-----BEGIN (.*)-----", "")
                .replaceAll("-----END (.*)-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    private static List<String> toStringList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof Collection<?>) {
            for (Object item : (Collection<?>) raw) {
                if (item != null) {
                    out.add(String.valueOf(item));
                }
            }
        }
        return out;
    }

    private static long toLong(Object val, long fallback) {
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        if (val instanceof String) {
            try {
                return Long.parseLong((String) val);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
