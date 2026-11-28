// GF256.java
// GF(2^8) 上の四則演算を提供するクラス
// 原始多項式: x^8 + x^4 + x^3 + x^2 + 1 = 0x11D

public class GF256 {

    private static final int PRIMITIVE = 0x11D;

    // α^i の値を格納する指数テーブル（0〜511、折り返しあり）
    private static final int[] EXP = new int[512];
    // ある値 v に対して α^i = v となる i を格納する対数テーブル
    private static final int[] LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = x;
            LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= PRIMITIVE;
        }
        // 剰余計算を簡略化するために 255 以降にも折り返してコピー
        for (int i = 255; i < 512; i++) EXP[i] = EXP[i - 255];
        LOG[0] = 0; // ゼロの対数は未定義だが 0 を入れておく
    }

    // GF(2^8) の加算 = XOR
    public static int add(int a, int b) {
        return (a ^ b) & 0xFF;
    }

    // GF(2^8) の乗算（対数テーブルを使う）
    public static int mul(int a, int b) {
        if ((a & 0xFF) == 0 || (b & 0xFF) == 0) return 0;
        return EXP[(LOG[a & 0xFF] + LOG[b & 0xFF]) % 255] & 0xFF;
    }

    // GF(2^8) の逆元: a * inv(a) = 1
    public static int inv(int a) {
        if ((a & 0xFF) == 0) throw new ArithmeticException("GF256: 0 の逆元は存在しない");
        return EXP[255 - LOG[a & 0xFF]] & 0xFF;
    }

    // α^e を返す（e は任意の整数、255 で折り返す）
    public static int alphaPow(int e) {
        e %= 255;
        if (e < 0) e += 255;
        return EXP[e] & 0xFF;
    }
}
