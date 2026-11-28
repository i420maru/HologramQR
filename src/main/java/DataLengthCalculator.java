import zxing.qrcode.decoder.Mode;
import zxing.qrcode.decoder.Version;

public class DataLengthCalculator {

    /**
     * 生バイト列を解析し、パディングを除いた「情報コード語」の長さを表示する
     * @param rawBytes 誤り訂正後の生データ
     * @param versionNumber バージョン番号
     */
    public static int countValidDataBits(byte[] rawBytes, int versionNumber) {
        if (rawBytes == null || rawBytes.length == 0) return 0;

        try {
            Version version = Version.getVersionForNumber(versionNumber);
            int totalBits = 0;
            int bitOffset = 0;
            int maxBits = rawBytes.length * 8;

            // --- ビットストリーム解析ループ ---
            while (bitOffset < maxBits) {
                // 残りが4ビット未満の場合、モード指示子すら読めないので終了（終端の一部とみなす）
                if (maxBits - bitOffset < 4) {
                    totalBits = maxBits; 
                    break;
                }

                // 1. モード指示子 (4bit) を読む
                int modeBits = readBits(rawBytes, bitOffset, 4);
                
                // 終端パターン (0000) が来たら終了
                if (modeBits == 0) {
                    // 終端パターン自体も情報コードの一部としてカウントする
                    // 規格上は4bitだが、容量の端数で切れる場合はその分だけ加算
                    int termBits = Math.min(4, maxBits - bitOffset);
                    totalBits = bitOffset + termBits;
                    break;
                }
                
                // モードに応じてビットポインタを進める
                bitOffset += 4;

                // 2. 文字数指示子の長さを取得
                Mode mode = Mode.forBits(modeBits);
                int countBitsLen = mode.getCharacterCountBits(version);

                // 文字数指示子を読む
                int charCount = readBits(rawBytes, bitOffset, countBitsLen);
                bitOffset += countBitsLen;

                // 3. データ本体のビット長を計算
                int dataBits = calcDataBits(mode, charCount);
                bitOffset += dataBits;
                
                // ここまでの長さを仮確定
                totalBits = bitOffset;
            }

            // 表示をやめて、計算したビット数を返す
            return totalBits;

        } catch (Exception e) {
            return 0; // エラー時は0を返す
        }
    }

    // 指定位置からビットを読み取るヘルパーメソッド
    private static int readBits(byte[] bytes, int bitOffset, int numBits) {
        int value = 0;
        for (int i = 0; i < numBits; i++) {
            int totalIndex = bitOffset + i;
            int byteIndex = totalIndex / 8;
            int bitInByte = 7 - (totalIndex % 8); // 左詰め
            
            if (byteIndex >= bytes.length) break;
            
            int bit = (bytes[byteIndex] >> bitInByte) & 1;
            value = (value << 1) | bit;
        }
        return value;
    }

    // 各モードのデータビット長を計算
    private static int calcDataBits(Mode mode, int count) {
        switch (mode) {
            case NUMERIC: // 数字: 3文字で10bit
                int num3 = count / 3;
                int rem = count % 3;
                int bits = num3 * 10;
                if (rem == 1) bits += 4;
                else if (rem == 2) bits += 7;
                return bits;
                
            case ALPHANUMERIC: // 英数字: 2文字で11bit
                int num2 = count / 2;
                int rem2 = count % 2;
                int bits2 = num2 * 11;
                if (rem2 == 1) bits2 += 6;
                return bits2;
                
            case BYTE: // 8bitバイト: 1文字8bit
                return count * 8;
                
            case KANJI: // 漢字: 1文字13bit
                return count * 13;
                
            default: // ECIや構造的連接などは今回は簡易的に0とするか、例外対応
                return 0;
        }
    }
}