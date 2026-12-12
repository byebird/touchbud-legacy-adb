// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.GeneralSecurityException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.math.BigInteger;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class LocalAdbKeyLoaderTest {
    private static byte[] pem(String label, byte[] der, String newline) {
        return ("-----BEGIN " + label + "-----" + newline
            + Base64.getMimeEncoder(64, newline.getBytes(StandardCharsets.US_ASCII)).encodeToString(der)
            + newline + "-----END " + label + "-----" + newline).getBytes(StandardCharsets.US_ASCII);
    }
    private static byte[] der(int tag, byte[] bytes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(tag);
        if (bytes.length < 128) out.write(bytes.length);
        else if (bytes.length < 256) { out.write(0x81); out.write(bytes.length); }
        else { out.write(0x82); out.write(bytes.length >>> 8); out.write(bytes.length); }
        out.writeBytes(bytes);
        return out.toByteArray();
    }
    @Test void parsesBothFormatsAndLineEndings() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        RSAPrivateCrtKey key = (RSAPrivateCrtKey) generator.generateKeyPair().getPrivate();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (BigInteger n : new BigInteger[]{BigInteger.ZERO,key.getModulus(),key.getPublicExponent(),
             key.getPrivateExponent(),key.getPrimeP(),key.getPrimeQ(),key.getPrimeExponentP(),
             key.getPrimeExponentQ(),key.getCrtCoefficient()}) body.writeBytes(der(2,n.toByteArray()));
        for (String newline : new String[]{"\n","\r\n"}) {
            assertArrayEquals(key.getEncoded(), LocalAdbKeyLoader.parse(pem("PRIVATE KEY",key.getEncoded(),newline)).getEncoded());
            assertArrayEquals(key.getEncoded(), LocalAdbKeyLoader.parse(pem("RSA PRIVATE KEY",der(0x30,body.toByteArray()),newline)).getEncoded());
        }
    }
    @Test void rejectsUnsupportedFormat() {
        assertThrows(GeneralSecurityException.class, () -> LocalAdbKeyLoader.parse("invalid".getBytes(StandardCharsets.US_ASCII)));
    }
}
