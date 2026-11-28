/*
javac -encoding UTF-8 -cp src/main/java -d bin src/main/java/Main.java
java -cp bin Main
*/

import zxing.common.BitArray;
import zxing.common.reedsolomon.GenericGF;
import zxing.common.reedsolomon.ReedSolomonDecoder;
import zxing.common.reedsolomon.ReedSolomonEncoder;
import zxing.qrcode.decoder.ErrorCorrectionLevel;
import zxing.qrcode.decoder.Mode;
import zxing.qrcode.decoder.Version;
import zxing.qrcode.encoder.ByteMatrix;
import zxing.qrcode.encoder.MaskUtil;
import zxing.qrcode.encoder.MatrixUtil;
import zxing.qrcode.encoder.QRCode;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.math.BigInteger;

public class Main {

    public static void main(String[] args) {

        // === ユーザーの入力 ここから ===
        int version = 3;
        String ecLevel = "M";
        String dataA = "https://sites.google.com/view/kobe-cx";
        String dataB = "https://sites.google.com/view/kobeabc";
        // === ユーザーの入力 ここまで =

        // モードの指定
        Mode mode = Mode.BYTE;

        // データ容量をビット数で求める
        Version qrVersion = Version.getVersionForNumber(version);
        ErrorCorrectionLevel qrEcLevel = ErrorCorrectionLevel.valueOf(ecLevel);
        int totalCodewords = qrVersion.getTotalCodewords();
        int ecCodewords = qrVersion.getECBlocksForLevel(qrEcLevel).getTotalECCodewords();
        int capacityBits = (totalCodewords - ecCodewords) * 8;

        // 情報コードA, Bを生成
        int[] informationCodeA = generateInformationCode(dataA, mode, qrVersion, capacityBits);
        int[] informationCodeB = generateInformationCode(dataB, mode, qrVersion, capacityBits);
        printHexSymbols("情報コードA", informationCodeA);
        printHexSymbols("情報コードB", informationCodeB);

        // 1ブロックのRS符号のパラメータを求めて表示する
        int k1 = informationCodeA.length;
        int n = totalCodewords;
        int k = n - ecCodewords;
        int t = (n - k) / 2;
        int d = n - k + 1;
        int d1 = 0;
        for (int i = 0; i < informationCodeA.length; i++) {
            if (informationCodeA[i] != informationCodeB[i]) {
                d1++;
            }
        }
        System.out.printf("k_dash = %d, k = %d, n = %d, t = %d, d = %d, d1 = %d%n", k1, k, n, t, d, d1);

        // 組織符号語cAを生成
        int[] codewordA = generateSystematicCodeword(informationCodeA, k, n);
        printHexSymbols("組織符号語A", codewordA);

        // 全数探索数を表示
        BigInteger exhaustiveSearchNum = BigInteger.ONE;
        for (int i = 1; i <= n - k; i++) {
            exhaustiveSearchNum = exhaustiveSearchNum.multiply(BigInteger.valueOf(k - k1 + i));
            exhaustiveSearchNum = exhaustiveSearchNum.divide(BigInteger.valueOf(i));
        }
        System.out.println("全数探索数: " + exhaustiveSearchNum);

        // 符号語Bを定義
        int[] codewordB = null;

        // 探索ループ
        codewordB = CodewordSearch.codewordSearch(codewordA, codewordB, informationCodeB, n, k, k1, t);

        // 符号語Cを生成
        int[] codewordC = new int[n];
        for (int i = 0; i < n; i++) {
            codewordC[i] = GF256.add(codewordA[i], codewordB[i]);
        }

        // 符号語Aからtシンボルを符号語Bのものに置き換える
        if (codewordB != null && codewordC != null) {
            int[] codewordAPrime = codewordA.clone();
            int substitutionsNum = 0;
            for (int i = 0; i < n && substitutionsNum < t; i++) {
                if (Integer.bitCount(codewordC[i]) > 2) {
                    codewordAPrime[i] = codewordB[i];
                    substitutionsNum++;
                }
            }
            printHexSymbols("系列A'", codewordAPrime);
        }

        // 符号語A'をもとにQRコードを生成

    }
    // メイン関数終了

    // 系列（情報コード、符号語、受信語などなど）を表示する関数
    static void printHexSymbols(String name, int[] series) {
        System.out.println(name);
        for (int index = 0; index < series.length; index++) {
            if (index > 0) {
                System.out.print(" ");
            }
            System.out.printf("%02X", series[index]);
        }
        System.out.println();
    }

    // 情報コードを生成する関数
    static int[] generateInformationCode(String data, Mode mode, Version version, int capacityBits) {
        BitArray bits = QREncoder.encodeDataBits(data, mode, version);
        int remainingBits = capacityBits - bits.getSize();
        bits.appendBits(0, Math.min(4, remainingBits));

        byte[] bytes = new byte[bits.getSizeInBytes()];
        bits.appendBits(0, bytes.length * 8 - bits.getSize());
        bits.toBytes(0, bytes, 0, bytes.length);

        int[] symbols = new int[bytes.length];
        for (int index = 0; index < bytes.length; index++) {
            symbols[index] = bytes[index] & 0xFF;
        }
        return symbols;
    }

    // 情報コードから組織符号語を生成する関数
    static int[] generateSystematicCodeword(int[] informationCode, int k, int n) {

        // 情報コードを符号語の先頭にコピー
        int[] codeword = new int[n];
        System.arraycopy(informationCode, 0, codeword, 0, informationCode.length);

        // 埋め草コードを埋める
        for (int paddingPosition = informationCode.length; paddingPosition < k; paddingPosition++) {
            if ((paddingPosition - informationCode.length) % 2 == 0) {
                codeword[paddingPosition] = 0xEC;
            } else {
                codeword[paddingPosition] = 0x11;
            }
        }

        // 検査符号追加
        ReedSolomonEncoder rsEncoder = new ReedSolomonEncoder(GenericGF.QR_CODE_FIELD_256);
        rsEncoder.encode(codeword, n - k);
        return codeword;
    }

}