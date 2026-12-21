package cn.zhihua.focus;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Run on a worker thread only. Each PIN gets an independent random salt. */
final class PinProof {
    static final int MIN=6, MAX=12;
    private static final int ROUNDS=600000;
    static boolean valid(char[] digits) {
        if(digits.length<MIN || digits.length>MAX) return false;
        for(char c:digits) if(c<'0' || c>'9') return false;
        return true;
    }
    private static byte[] derive(char[] digits,byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(digits,salt,ROUNDS,256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {spec.clearPassword();}
    }
    static String create(char[] digits) throws GeneralSecurityException {
        if(!valid(digits)) throw new IllegalArgumentException("Invalid PIN");
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        byte[] key=derive(digits,salt);
        try {
            return "v1."+Base64.getEncoder().encodeToString(salt)+"."+Base64.getEncoder().encodeToString(key);
        } finally {Arrays.fill(key,(byte)0);}
    }
    static boolean matches(char[] digits,String proof) throws GeneralSecurityException {
        if(!valid(digits) || proof==null) return false;
        String[] parts=proof.split("[.]");
        if(parts.length!=3 || !parts[0].equals("v1")) return false;
        try {
            byte[] salt=Base64.getDecoder().decode(parts[1]),expected=Base64.getDecoder().decode(parts[2]);
            if(salt.length!=16 || expected.length!=32) return false;
            byte[] key=derive(digits,salt);
            try {return MessageDigest.isEqual(expected,key);}
            finally {Arrays.fill(key,(byte)0);Arrays.fill(expected,(byte)0);}
        } catch(IllegalArgumentException malformed) {return false;}
    }
}
