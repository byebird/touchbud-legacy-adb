// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;

import dadb.AdbKeyPair;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.GeneralSecurityException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

/** Desktop-only reader for locally stored, unencrypted ADB RSA keys.
 * Accepts both common PEM encodings without rewriting the existing key files.
 */
final class LocalAdbKeyLoader {
    private LocalAdbKeyLoader() {}

    static AdbKeyPair read(Path privateFile, Path publicFile) throws IOException, GeneralSecurityException {
        byte[] pem = Files.readAllBytes(privateFile);
        byte[] publicBytes = Files.readAllBytes(publicFile);
        try {
            return new AdbKeyPair(parse(pem), Arrays.copyOf(publicBytes, publicBytes.length + 1));
        } finally {
            Arrays.fill(pem, (byte)0);
        }
    }

    static PrivateKey parse(byte[] pem) throws GeneralSecurityException {
        String text = new String(pem, StandardCharsets.US_ASCII).trim();
        boolean pkcs1 = text.startsWith("-----BEGIN RSA PRIVATE KEY-----");
        String label = pkcs1 ? "RSA PRIVATE KEY" : "PRIVATE KEY";
        String begin = "-----BEGIN " + label + "-----";
        String end = "-----END " + label + "-----";
        if (!text.startsWith(begin) || !text.endsWith(end))
            throw new GeneralSecurityException("Unsupported unencrypted RSA PEM format");
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(text.substring(begin.length(), text.length()-end.length())
                    .replaceAll("\\s+", ""));
        } catch (IllegalArgumentException e) {
            throw new GeneralSecurityException("Invalid RSA PEM encoding");
        }
        byte[] pkcs8 = pkcs1 ? wrapPkcs1(decoded) : decoded;
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        } finally {
            Arrays.fill(decoded, (byte)0);
            if (pkcs8 != decoded) Arrays.fill(pkcs8, (byte)0);
        }
    }

    private static byte[] wrapPkcs1(byte[] rsa) {
        byte[] prefix = {0x02, 0x01, 0x00, 0x30, 0x0d, 0x06, 0x09,
                0x2a, (byte)0x86, 0x48, (byte)0x86, (byte)0xf7, 0x0d, 0x01, 0x01, 0x01, 0x05, 0x00};
        byte[] octets = der(0x04, rsa);
        byte[] body = new byte[prefix.length + octets.length];
        System.arraycopy(prefix, 0, body, 0, prefix.length);
        System.arraycopy(octets, 0, body, prefix.length, octets.length);
        try { return der(0x30, body); }
        finally { Arrays.fill(octets, (byte)0); Arrays.fill(body, (byte)0); }
    }

    private static byte[] der(int tag, byte[] payload) {
        int n = payload.length;
        int count = n < 128 ? 0 : (32 - Integer.numberOfLeadingZeros(n) + 7) / 8;
        byte[] out = new byte[2 + count + n];
        out[0] = (byte)tag;
        out[1] = (byte)(count == 0 ? n : 0x80 | count);
        for (int i = 0; i < count; i++) out[2 + i] = (byte)(n >>> (8 * (count - 1 - i)));
        System.arraycopy(payload, 0, out, 2 + count, n);
        return out;
    }
}
