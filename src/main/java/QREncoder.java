import zxing.common.BitArray;
import zxing.common.reedsolomon.GenericGF;
import zxing.common.reedsolomon.ReedSolomonEncoder;
import zxing.qrcode.decoder.ErrorCorrectionLevel;
import zxing.qrcode.decoder.Mode;
import zxing.qrcode.decoder.Version;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class QREncoder {

    // ----------------------------------------------------------------
    // ① データビット列を作る
    //    モードインジケータ(4bit) + 文字数(可変) + データ本体
    // ----------------------------------------------------------------
    public static BitArray encodeDataBits(String data, Mode mode, Version version) {
        BitArray bits = new BitArray();

        // モードインジケータ（バイトモードなら 0100 = 4）
        bits.appendBits(mode.getBits(), 4);

        // 文字数インジケータ（バージョンによってビット数が違う）
        int charCountBits = mode.getCharacterCountBits(version);
        int dataLen = (mode == Mode.BYTE)
                        ? data.getBytes(StandardCharsets.ISO_8859_1).length
                        : data.length();
        bits.appendBits(dataLen, charCountBits);

        // データ本体をビット列に追加（バイトモード: 各バイトを8ビットで）
        byte[] bytes = data.getBytes(StandardCharsets.ISO_8859_1);
        for (byte b : bytes) {
            bits.appendBits(b & 0xFF, 8);
        }
        return bits;
    }

    // ----------------------------------------------------------------
    // ② 終端記号・パディングを追加してデータ符号語を確定する
    // ----------------------------------------------------------------
    public static byte[] buildDataCodewords(BitArray dataBits,
                                            int numDataCodewords) {
        // 終端記号: 0000 を最大4ビット追加（残りが4未満なら残り分だけ）
        int totalDataBits = numDataCodewords * 8;
        int terminatorLen = Math.min(4, totalDataBits - dataBits.getSize());
        for (int i = 0; i < terminatorLen; i++) dataBits.appendBit(false);

        // 8の倍数になるまで 0 で埋める
        while (dataBits.getSize() % 8 != 0) dataBits.appendBit(false);

        // 残りのバイトを 0xEC, 0x11 交互で埋める（パディング）
        int idx = 0;
        while (dataBits.getSize() < totalDataBits) {
            dataBits.appendBits((idx % 2 == 0) ? 0xEC : 0x11, 8);
            idx++;
        }

        // BitArray → byte[] に変換
        byte[] codewords = new byte[numDataCodewords];
        for (int i = 0; i < numDataCodewords; i++) {
            int val = 0;
            for (int bit = 0; bit < 8; bit++) {
                if (dataBits.get(i * 8 + bit)) val |= (1 << (7 - bit));
            }
            codewords[i] = (byte) val;
        }
        return codewords;
    }

    // ----------------------------------------------------------------
    // ③ ブロック分割 → リード・ソロモンで誤り訂正符号語を生成
    // ----------------------------------------------------------------
    public static List<int[]> generateBlocks(byte[] dataCodewords,
                                             Version version,
                                             ErrorCorrectionLevel ecLevel) throws Exception {
        Version.ECBlocks ecBlocks = version.getECBlocksForLevel(ecLevel);
        int eccPerBlock = ecBlocks.getECCodewordsPerBlock();
        ReedSolomonEncoder rsEncoder =
            new ReedSolomonEncoder(GenericGF.QR_CODE_FIELD_256);

        List<int[]> allBlocks = new ArrayList<>();
        int offset = 0;

        for (Version.ECB ecb : ecBlocks.getECBlocks()) {
            for (int i = 0; i < ecb.getCount(); i++) {
                int dataLen = ecb.getDataCodewords();

                // このブロックのデータ符号語を切り出す
                int[] block = new int[dataLen + eccPerBlock];
                for (int j = 0; j < dataLen; j++) {
                    block[j] = dataCodewords[offset + j] & 0xFF;
                }
                offset += dataLen;

                // RS符号でブロック配列を in-place で拡張（後半に誤り訂正符号語が入る）
                rsEncoder.encode(block, eccPerBlock);

                allBlocks.add(block);
            }
        }
        return allBlocks;
    }

    // ----------------------------------------------------------------
    // ④ インターリーブ: ブロックを縦読みで1本の配列に並べる
    // ----------------------------------------------------------------
    public static byte[] interleave(List<int[]> blocks,
                                    Version version,
                                    ErrorCorrectionLevel ecLevel) {
        Version.ECBlocks ecBlocks = version.getECBlocksForLevel(ecLevel);
        int eccPerBlock = ecBlocks.getECCodewordsPerBlock();
        int totalCodewords = version.getTotalCodewords();

        byte[] result = new byte[totalCodewords];
        int pos = 0;

        // データ部を縦読み
        int maxDataLen = 0;
        for (int[] b : blocks) {
            int dataLen = b.length - eccPerBlock;
            if (dataLen > maxDataLen) maxDataLen = dataLen;
        }
        for (int i = 0; i < maxDataLen; i++) {
            for (int[] b : blocks) {
                int dataLen = b.length - eccPerBlock;
                if (i < dataLen) result[pos++] = (byte) b[i];
            }
        }

        // EC部を縦読み
        for (int i = 0; i < eccPerBlock; i++) {
            for (int[] b : blocks) {
                int dataLen = b.length - eccPerBlock;
                result[pos++] = (byte) b[dataLen + i];
            }
        }

        return result;
    }

    // ----------------------------------------------------------------
    // 結果を16進数で表示するユーティリティ
    // ----------------------------------------------------------------
    public static void printCodewords(String label, byte[] codewords) {
        System.out.println(label);
        for (int i = 0; i < codewords.length; i++) {
            System.out.printf("%02X ", codewords[i] & 0xFF);
            if ((i + 1) % 16 == 0) System.out.println();
        }
        System.out.println();
    }

    // 整数値を n ビットの2進数文字列に変換
    static String toBinStr(int val, int bits) {
        StringBuilder sb = new StringBuilder();
        for (int i = bits - 1; i >= 0; i--) {
            sb.append((val >> i) & 1);
        }
        return sb.toString();
    }
}
