// zxingに新たに追加したファイル

package zxing.qrcode.decoder;

public class CorrectionDebugger {

    /**
     * 訂正前後の配列を比較し、誤り訂正数をグループ・ブロック番号付きで表示する
     * 
     * （何バイト目が直ったかという詳細は表示しない）
     */

    // 表示用の文字をためておくためのバッファ（貯金箱）を作ります
    public static StringBuilder logBuffer = new StringBuilder();

    // 貯金箱を空っぽにするメソッド
    public static void clearLog() {
        logBuffer.setLength(0);
    }

    public static void printCorrectionSummary(int groupNumber, int blockNumber, int totalCodewords, int dataCodewords,
            int[] before, int[] after) {
        if (before == null || after == null || before.length != after.length) {
            return;
        }

        int errorCount = 0;
        // 配列を走査して、食い違っている数をカウントする
        for (int i = 0; i < before.length; i++) {
            if (before[i] != after[i]) {
                errorCount++;
            }
        }

        // 誤りのあったシンボル数を表示
        String msg = String.format("(%d,%d)RS符号 - %d番目のRSブロック : %dシンボルの誤り<br>",
                totalCodewords, dataCodewords, blockNumber, errorCount);

        logBuffer.append(msg);

    }
}