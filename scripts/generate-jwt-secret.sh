#!/usr/bin/env bash
set -euo pipefail

temporary_directory=$(mktemp -d)
trap 'rm -f "$temporary_directory/GenerateJwtSecret.java" "$temporary_directory/GenerateJwtSecret.class"; rmdir "$temporary_directory"' EXIT

cat > "$temporary_directory/GenerateJwtSecret.java" <<'JAVA'
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.UUID;

public final class GenerateJwtSecret {
    private GenerateJwtSecret() {}

    public static void main(String[] args) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = generator.generateKeyPair();
        ECPublicKey publicKey = (ECPublicKey) pair.getPublic();
        ECPrivateKey privateKey = (ECPrivateKey) pair.getPrivate();
        String kid = UUID.randomUUID().toString();

        System.out.printf(
                "{\"current\":{\"kty\":\"EC\",\"crv\":\"P-256\",\"x\":\"%s\",\"y\":\"%s\",\"d\":\"%s\",\"use\":\"sig\",\"alg\":\"ES256\",\"kid\":\"%s\"},\"previous\":null}%n",
                encode(publicKey.getW().getAffineX()),
                encode(publicKey.getW().getAffineY()),
                encode(privateKey.getS()),
                kid);
    }

    private static String encode(BigInteger value) {
        byte[] source = value.toByteArray();
        int sourceOffset = source.length > 32 && source[0] == 0 ? 1 : 0;
        int length = source.length - sourceOffset;
        if (length > 32) {
            throw new IllegalStateException("EC P-256 coordinate is unexpectedly large.");
        }

        byte[] coordinate = new byte[32];
        System.arraycopy(source, sourceOffset, coordinate, coordinate.length - length, length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(coordinate);
    }
}
JAVA

javac -d "$temporary_directory" "$temporary_directory/GenerateJwtSecret.java"
java -cp "$temporary_directory" GenerateJwtSecret
