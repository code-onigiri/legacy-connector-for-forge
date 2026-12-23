package legacyconnector.v1_12_2.net.minecraft.util;

import java.security.Key;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import net.minecraft.util.Crypt;
import net.minecraft.util.CryptException;

/** The login handshake's key helpers. The algorithms did not change since (AES-128, RSA-1024, SHA-1), so the modern game's do the work; null on failure, as before. */
public class CryptManager {
    private interface Work<T> {
        T run() throws CryptException;
    }

    private static <T> T orNull(Work<T> work) {
        try {
            return work.run();
        } catch (CryptException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Crypt").warn("Key operation failed: {}", e.toString());
            return null;
        }
    }

    public static SecretKey createNewSharedKey() {
        return orNull(Crypt::generateSecretKey);
    }

    public static KeyPair generateKeyPair() {
        return orNull(Crypt::generateKeyPair);
    }

    /** The hash both sides send to the session server: server id, shared key and public key. */
    public static byte[] getServerIdHash(String serverId, PublicKey publicKey, SecretKey secretKey) {
        return orNull(() -> Crypt.digestData(serverId, publicKey, secretKey));
    }

    public static PublicKey decodePublicKey(byte[] encodedKey) {
        return orNull(() -> Crypt.byteToPublicKey(encodedKey));
    }

    public static SecretKey decryptSharedKey(PrivateKey key, byte[] secretKeyEncrypted) {
        return orNull(() -> Crypt.decryptByteToSecretKey(key, secretKeyEncrypted));
    }

    public static byte[] encryptData(Key key, byte[] data) {
        return orNull(() -> Crypt.encryptUsingKey(key, data));
    }

    public static byte[] decryptData(Key key, byte[] data) {
        return orNull(() -> Crypt.decryptUsingKey(key, data));
    }

    /** The AES/CFB8 cipher of the connection. */
    public static Cipher createNetCipherInstance(int opMode, Key key) {
        return orNull(() -> Crypt.getCipher(opMode, key));
    }
}
