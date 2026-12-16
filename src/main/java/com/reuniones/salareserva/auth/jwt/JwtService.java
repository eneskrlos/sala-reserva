package com.reuniones.salareserva.auth.jwt;

import com.reuniones.salareserva.auth.domain.RolUsuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

/**
 * Generación y validación de tokens JWT firmados con HMAC-SHA256 (jjwt 0.12.x).
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;
    private final long refreshExpirationMs;

    public JwtService(JwtProperties properties) {
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.expirationMs = properties.expirationMs();
        this.refreshExpirationMs = properties.refreshExpirationMs();
    }

    /** Genera un token cuyo subject es el username. */
    public String generarToken(String username) {
        return construir(username, null);
    }

    /**
     * Genera un token cuyo subject es el username e incluye el rol como claim {@code rol}.
     * El claim es informativo para el cliente (p. ej. el front enruta por rol); la autorización
     * en el servidor sigue basándose en las authorities de {@code UserDetails}, no en el token.
     */
    public String generarToken(String username, RolUsuario rol) {
        return construir(username, rol);
    }

    private String construir(String username, RolUsuario rol) {
        Date ahora = new Date();
        Date expira = new Date(ahora.getTime() + expirationMs);

        var builder = Jwts.builder()
                .subject(username)
                .issuedAt(ahora)
                .expiration(expira);
        if (rol != null) {
            builder.claim("rol", rol.name());
        }
        return builder.signWith(key).compact();
    }

    /** Extrae el username (subject) del token. Lanza excepción si el token es inválido. */
    public String extraerUsername(String token) {
        return parseClaims(token).getSubject();
    }

    /** Extrae el claim {@code rol} del token, o {@code null} si no lo lleva. */
    public String extraerRol(String token) {
        return parseClaims(token).get("rol", String.class);
    }

    /** El token es válido si el subject coincide con el usuario y no está expirado. */
    public boolean esValido(String token, UserDetails userDetails) {
        try {
            Claims claims = parseClaims(token);
            return claims.getSubject().equals(userDetails.getUsername())
                    && claims.getExpiration().after(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    
}
