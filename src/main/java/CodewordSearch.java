import java.util.Arrays;

public class CodewordSearch {

    public static int[] codewordSearch(
            int[] codewordA, int[] informationCodeB,
            int n, int k, int k1, int t) {

        // 候補の先頭n - k個を最初の組み合わせとする
        int[] erasurePositions = new int[n - k];
        for (int i = 0; i < erasurePositions.length; i++) {
            erasurePositions[i] = n - 1 - i;
        }

        // 時間計測開始
        long startTime = System.nanoTime();

        // ハイスコアの定義
        int targetDistance = 2;
        int bestDistanceGap = Integer.MAX_VALUE;
        int bestDistanceA1B1 = 0;
        int[] bestCodewordB = null;
        int[] bestErasurePositions = null;
        int[] bestOnebitSymbPositions = null;
        int bestOnebitPositionSum = 0;
        int bestSearchCount = 0;

        // 探索ループ
        int searchCount = 0;
        while (searchCount < 1000000) {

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

            // 符号語A'とB'の距離を測る
            int distanceAB = 0;
            for (int i = 0; i < n; i++) {
                if (codewordC[i] != 0) {
                    distanceAB++;
                }
            }
            int distanceA1B1 =  distanceAB - (2 * t);

            // 符号語Cの1ビットシンボルの個数と位置を記録
            int[] onebitSymbolPositions = new int[n];
            int onebitSymbolNum = 0;
            int onebitPositionSum = 0;
            for (int i = 0; i < n; i++) {
                if (Integer.bitCount(codewordC[i]) == 1) {
                    onebitSymbolPositions[onebitSymbolNum] = i;
                    onebitSymbolNum++;
                    onebitPositionSum++;
                }
            }
            int[] recordedPositions = Arrays.copyOf(onebitSymbolPositions, onebitSymbolNum);

            // 探索ループ中の表示
            // System.out.println("探索"+ searchCount + "回目");
            // System.out.println("消失位置: " + java.util.Arrays.toString(erasurePositions));
            // System.out.println("符号語A'B'間の距離: " + distanceA1B1);
            // System.out.println("符号語A+Bの1ビットシンボルの個数: " + onebitSymbolNum);
            // System.out.println("1ビットシンボルの位置番号: " + Arrays.toString(recordedPositions));
            // System.out.println("");

            // 条件1: 符号語間距離ABが2t+2以下
            // 条件2: 末尾2シンボルが1ビットシンボル
            // この2つの条件を両方満たしたとき強制的に探索を終了
            if ((distanceA1B1 <= targetDistance) &&
                    (Integer.bitCount(codewordC[n - 2]) == 1 && Integer.bitCount(codewordC[n - 1]) == 1)) {
                bestCodewordB = codewordB;
                bestSearchCount = searchCount;
                bestErasurePositions = erasurePositions.clone();
                bestDistanceA1B1 = distanceA1B1;
                bestOnebitSymbPositions = recordedPositions;
                bestOnebitPositionSum = onebitPositionSum;
                break;
            }

            // 不合格でも、目標距離との差が縮まった場合は記録を更新する
            int distanceGap = Math.abs(distanceA1B1 - targetDistance);
            if (distanceGap < bestDistanceGap) {
                bestDistanceGap = distanceGap;
                bestCodewordB = codewordB;
                bestSearchCount = searchCount;
                bestErasurePositions = erasurePositions.clone();
                bestDistanceA1B1 = distanceA1B1;
                bestOnebitSymbPositions = recordedPositions;
                bestOnebitPositionSum = onebitPositionSum;
            }
            // AB間の距離が同じな場合、1ビットシンボルが増えた候補を採用する
            else if (distanceA1B1 == bestDistanceA1B1 && onebitSymbolNum > bestOnebitSymbPositions.length) {
                bestDistanceGap = distanceGap;
                bestCodewordB = codewordB;
                bestSearchCount = searchCount;
                bestErasurePositions = erasurePositions.clone();
                bestDistanceA1B1 = distanceA1B1;
                bestOnebitSymbPositions = recordedPositions;
                bestOnebitPositionSum = onebitPositionSum;
            }
            // 1ビットシンボルの個数も同じなら、その位置番号の和が大きい候補を採用する
            else if ((distanceA1B1 == bestDistanceA1B1) && (onebitSymbolNum == bestOnebitSymbPositions.length)
                    && (onebitPositionSum > bestOnebitPositionSum)) {
                bestDistanceGap = distanceGap;
                bestCodewordB = codewordB;
                bestSearchCount = searchCount;
                bestErasurePositions = erasurePositions.clone();
                bestDistanceA1B1 = distanceA1B1;
                bestOnebitSymbPositions = recordedPositions;
                bestOnebitPositionSum = onebitPositionSum;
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

        }

        // 時間計測終了
        long elapsedNanoTime = System.nanoTime() - startTime;
        double elapsedTime = elapsedNanoTime / 1_000_000_000.0;

        // ベストなパターンに関して、2ビットシンボルを考える
        int[] twobitSymbPositions = new int[n];
        int twobitSymbCount = 0;
        for(int i = 0; i < n; i++){
            int difference = GF256.add(codewordA[i], bestCodewordB[i]);
            if(Integer.bitCount(difference) == 2){
                twobitSymbPositions[twobitSymbCount] = i;
                twobitSymbCount++;
            }
        }
        int[] recordedTwobitSymbPositions = Arrays.copyOf(twobitSymbPositions, twobitSymbCount);

        // 最終的に返す符号語Bの表示
        System.out.println("");
        System.out.println("最良符号語B");
        System.out.println("探索"+ bestSearchCount + "回目");
        System.out.println("消失位置: " + java.util.Arrays.toString(bestErasurePositions));
        System.out.println("符号語A'B'間の距離: " + bestDistanceA1B1);
        System.out.println("符号語AB間の1ビットシンボルの個数: " + bestOnebitSymbPositions.length);
        System.out.println("1ビットシンボルの位置番号: " + Arrays.toString(bestOnebitSymbPositions));
        System.out.println("2ビットシンボルの位置番号: " + Arrays.toString(recordedTwobitSymbPositions));
        System.out.println("");

        // 探索終了後の表示
        System.out.println("探索回数: " + searchCount + "回");
        System.out.println("探索時間: " + elapsedTime + " 秒");

        // 条件を満たした符号語Bを返す
        return bestCodewordB;

    }
}
