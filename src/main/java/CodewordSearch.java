import java.util.Arrays;

public class CodewordSearch {

    public static int[] codewordSearch(
            int[] codewordA, int[] matchedCodewordB, int[] informationCodeB,
            int n, int k, int k1, int t) {

        // 候補の先頭n - k個を最初の組み合わせとする
        int[] erasurePositions = new int[n - k];
        for (int i = 0; i < erasurePositions.length; i++) {
            erasurePositions[i] = n - 1 - i;
        }

        // 時間計測開始
        long startTime = System.nanoTime();

        // 探索ループ
        int searchCount = 0;
        while (true) {

            // 探索数を更新
            searchCount++;

            // 試行ごとに符号語Aを複製し、情報コードBを先頭にコピーする
            int[] erasuredCodewordB = codewordA.clone();
            System.arraycopy(informationCodeB, 0, erasuredCodewordB, 0, informationCodeB.length);

            // 現在の組み合わせが指す位置を消失させる
            for (int i = 0; i < erasurePositions.length; i++) {
                int erasurePosition = erasurePositions[i];
                erasuredCodewordB[erasurePosition] = 0;
            }

            // 消失点を含んだ符号語Bをユークリッド法で復号
            int[] codewordB = RSErasure.decodeWithErasures(erasuredCodewordB, n, n - k, erasurePositions);

            // 符号語AとBの和Cを作る
            int[] codewordC = new int[n];
            for (int i = 0; i < n; i++) {
                codewordC[i] = GF256.add(codewordA[i], codewordB[i]);
            }

            // 符号語AB間の距離を測る
            int distanceAB = 0;
            for (int i = 0; i < n; i++) {
                if (codewordC[i] != 0) {
                    distanceAB++;
                }
            }

            // 符号語Cの1ビットシンボルの個数と位置を記録
            int[] onebitSymbolPositions = new int[n];
            int onebitSymbolNum = 0;
            for (int i = 0; i < n; i++) {
                if (Integer.bitCount(codewordC[i]) == 1) {
                    onebitSymbolPositions[onebitSymbolNum] = i;
                    onebitSymbolNum++;
                }
            }
            int[] recordedPositions = Arrays.copyOf(onebitSymbolPositions, onebitSymbolNum);

            // 探索ループ中の表示
            System.out.println("消失位置: " + java.util.Arrays.toString(erasurePositions));
            System.out.println("符号語AB間の距離: " + distanceAB);
            System.out.println("符号語A+Bの1ビットシンボルの個数: " + onebitSymbolNum);
            System.out.println("1ビットシンボルの位置番号: " + Arrays.toString(recordedPositions));

            // 条件1: 符号語間距離ABが2t+2
            // 条件2: 末尾2シンボルが1ビットシンボル
            // この2つの条件を両方満たしたとき探索を終了
            if (distanceAB == 2 * t + 2 &&
                    (Integer.bitCount(codewordC[n - 2]) == 1 && Integer.bitCount(codewordC[n - 1]) == 1)) {
                System.out.println("");
                matchedCodewordB = codewordB;
                break;
            }

            // 右側の要素の分だけ位置を残し、まだ減らせる要素を右から探す
            int candidateStart = informationCodeB.length;
            int erasureCount = erasurePositions.length;
            int updateIndex = erasureCount - 1;
            while (updateIndex >= 0 &&
                    erasurePositions[updateIndex] == candidateStart + (erasureCount - 1 - updateIndex)) {
                updateIndex--;
            }

            // すべての組み合わせを探索したら終了
            if (updateIndex < 0) {
                break;
            }

            // 選んだ要素を1減らし、その右側を連続する降順の位置番号で埋める
            erasurePositions[updateIndex]--;
            for (int i = updateIndex + 1; i < erasureCount; i++) {
                erasurePositions[i] = erasurePositions[i - 1] - 1;
            }
            System.out.println("");

        }

        // 時間計測終了
        long elapsedNanoTime = System.nanoTime() - startTime;
        double elapsedTime = elapsedNanoTime / 1_000_000_000.0;

        // 探索終了後の表示
        System.out.println("探索回数: " + searchCount + "回");
        System.out.println("探索時間: " + elapsedTime + " 秒");

        // 条件を満たした符号語Bを返す
        return matchedCodewordB;

    }
}
