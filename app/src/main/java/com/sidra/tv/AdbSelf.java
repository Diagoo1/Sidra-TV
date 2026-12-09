package com.sidra.tv;

import android.content.Context;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

import javax.crypto.Cipher;

/**
 * The TV's own debugging service, spoken to from the app over the loopback address: the same thing a computer's adb does, so Sidra can set itself up
 * (permissions, default home, accessibility) without a computer. It is only used by the setup screen, only with fixed commands, and the key it
 * made is deleted when the setup finishes. Protocol: android.googlesource.com/platform/packages/modules/adb (protocol.txt).
 */
final class AdbSelf {
    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257;
    private static final byte[] SHA1_PREFIX = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    interface Waiting { void onPrompt(); }

    private final Socket sock;
    private final DataInputStream in;
    private final OutputStream out;
    private int ids = 1;

    private AdbSelf(Socket s) throws IOException { sock = s; in = new DataInputStream(s.getInputStream()); out = s.getOutputStream(); }

    // ---------- keys ----------
    static synchronized KeyPair keys(Context c) throws IOException {
        File priv = new File(c.getFilesDir(), "adbkey"), pub = new File(c.getFilesDir(), "adbkey.pub");
        try {
            KeyFactory f = KeyFactory.getInstance("RSA");
            if (priv.exists() && pub.exists()) {
                try { return new KeyPair(f.generatePublic(new X509EncodedKeySpec(read(pub))), f.generatePrivate(new PKCS8EncodedKeySpec(read(priv)))); } catch (Exception ignored) { }
            }
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            KeyPair p = g.generateKeyPair();
            write(priv, p.getPrivate().getEncoded());
            write(pub, p.getPublic().getEncoded());
            return p;
        } catch (java.security.GeneralSecurityException e) { throw new IOException(e.getMessage()); }
    }

    static void forgetKey(Context c) { new File(c.getFilesDir(), "adbkey").delete(); new File(c.getFilesDir(), "adbkey.pub").delete(); }

    private static byte[] read(File f) throws IOException {
        try (FileInputStream i = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = i.read(b)) > 0) o.write(b, 0, n);
            return o.toByteArray();
        }
    }

    private static void write(File f, byte[] d) throws IOException { try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); } }

    // ---------- connection ----------
    /** connects to the TV's own debugging; if the TV does not know this app's key yet it shows «Allow USB debugging?» and waits for the answer */
    static AdbSelf connect(Context c, int waitMs, Waiting w) throws IOException {
        KeyPair kp = keys(c);
        Socket s = new Socket();
        try { s.connect(new InetSocketAddress("127.0.0.1", 5555), 3000); }
        catch (IOException e) { s.close(); throw new IOException("closed"); }
        s.setSoTimeout(10000);
        AdbSelf a = new AdbSelf(s);
        try {
            a.send(CNXN, 0x01000001, 256 * 1024, "host::\0".getBytes(StandardCharsets.US_ASCII));
            boolean signed = false, offered = false;
            while (true) {
                int[] h = new int[3];
                byte[] d;
                try { d = a.read(h); } catch (EOFException e) { throw new IOException(offered ? "refused" : "noanswer"); } catch (java.net.SocketTimeoutException e) { throw new IOException(offered ? "refused" : "noanswer"); }
                if (h[0] == CNXN) { s.setSoTimeout(30000); return a; }
                if (h[0] != AUTH || h[1] != 1) throw new IOException("unexpected");
                if (!signed) { a.send(AUTH, 2, 0, sign(kp, d)); signed = true; }
                else if (!offered) {
                    a.send(AUTH, 3, 0, blob(kp));
                    offered = true;
                    if (w != null) w.onPrompt();
                    s.setSoTimeout(waitMs);
                } else throw new IOException("refused");
            }
        } catch (IOException | RuntimeException e) { a.close(); throw e; }
    }

    /** runs one shell command and returns what it printed (output and errors together) */
    String shell(String cmd) throws IOException {
        int local = ids++;
        send(OPEN, local, 0, ("shell:" + cmd + "\0").getBytes(StandardCharsets.UTF_8));
        int remote = 0;
        ByteArrayOutputStream r = new ByteArrayOutputStream();
        while (true) {
            int[] h = new int[3];
            byte[] d = read(h);
            if (h[2] != local) continue;
            if (h[0] == OKAY) remote = h[1];
            else if (h[0] == WRTE) { r.write(d); if (r.size() > 1 << 20) throw new IOException("too much output"); send(OKAY, local, h[1], null); }
            else if (h[0] == CLSE) { if (remote != 0) send(CLSE, local, h[1], null); return r.toString("UTF-8"); }
        }
    }

    void close() { try { sock.close(); } catch (IOException ignored) { } }

    // ---------- wire ----------
    private byte[] read(int[] head) throws IOException {
        byte[] hd = new byte[24];
        in.readFully(hd);
        ByteBuffer b = ByteBuffer.wrap(hd).order(ByteOrder.LITTLE_ENDIAN);
        int cmd = b.getInt(), a0 = b.getInt(), a1 = b.getInt(), len = b.getInt();
        b.getInt();
        if ((cmd ^ 0xffffffff) != b.getInt() || len < 0 || len > (1 << 20)) throw new IOException("bad message");
        byte[] d = new byte[len];
        in.readFully(d);
        head[0] = cmd; head[1] = a0; head[2] = a1;
        return d;
    }

    private void send(int cmd, int a0, int a1, byte[] d) throws IOException {
        int len = d == null ? 0 : d.length, sum = 0;
        if (d != null) for (byte x : d) sum += x & 0xff;
        ByteBuffer b = ByteBuffer.allocate(24 + len).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(cmd).putInt(a0).putInt(a1).putInt(len).putInt(sum).putInt(cmd ^ 0xffffffff);
        if (d != null) b.put(d);
        out.write(b.array());
        out.flush();
    }

    private static byte[] sign(KeyPair kp, byte[] token) throws IOException {
        try {
            byte[] blk = new byte[256];
            blk[1] = 1;
            int sep = blk.length - SHA1_PREFIX.length - token.length - 1;
            for (int i = 2; i < sep; i++) blk[i] = (byte) 0xff;
            System.arraycopy(SHA1_PREFIX, 0, blk, sep + 1, SHA1_PREFIX.length);
            System.arraycopy(token, 0, blk, sep + 1 + SHA1_PREFIX.length, token.length);
            Cipher c = Cipher.getInstance("RSA/ECB/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, kp.getPrivate());
            return c.doFinal(blk);
        } catch (java.security.GeneralSecurityException e) { throw new IOException(e.getMessage()); }
    }

    private static byte[] blob(KeyPair kp) {
        RSAPublicKey k = (RSAPublicKey) kp.getPublic();
        BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        BigInteger inv = r32.subtract(n.mod(r32).modInverse(r32)), rr = BigInteger.ONE.shiftLeft(4096).mod(n);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(inv.intValue()).put(le(n)).put(le(rr)).putInt(k.getPublicExponent().intValue());
        return (Base64.encodeToString(b.array(), Base64.NO_WRAP) + " sidra@tv\0").getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] le(BigInteger v) {
        byte[] big = v.toByteArray(), r = new byte[256];
        for (int i = 0; i < 256 && i < big.length; i++) r[i] = big[big.length - 1 - i];
        return r;
    }
}
