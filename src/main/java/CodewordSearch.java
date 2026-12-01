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
        int bestDistanceA1B1 = 0;
        int[] bestCodewordB = null;
        int[] bestErasurePositions = null;
        int[] bestOnebitSymbPositions = null;
        int bestOnebitPositionSum = 0;
        int bestSearchCount = 0;

        // 探索ループ
        int searchCount = 0;
        while (true) {

            // 探索数を1増やす
            searchCount++;

            // 符号語Aを複製し、情報コードBを先頭にコピーする
            int[] erasuredCodewordB = codewordA.clone();
            System.arraycopy(informationCodeB, 0, erasuredCodewordB, 0, informationCodeB.length);

            // 現在の組み合わせが指す位置を消失させる
            for (int i = 0; i < erasurePositions.length; i++) {
                int erasurePosition = erasurePositions[i];
                erasuredCodewordB[erasurePosition] = 0;
            }

            // 消失点を含んだ符号語Bをユークリッド法で復号
            int[] codewordB = RSErasure.decodeWithErasures(erasuredCodewordB, n, n - k, erasurePositions);

            // 復号できた組だけ、距離とドットの条件を表示する
            if (codewordB != null) {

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
                int distanceA1B1 = distanceAB - (2 * t);

                // 消失数がn-k未満で復号できた回を表示する
                // if (erasurePositions.length < n - k) {
                // System.out.println("探索" + searchCount + "回目");
                // System.out.println("消失点の個数" + erasurePositions.length);
                // System.out.println("消失位置: " + Arrays.toString(erasurePositions));
                // System.out.println("符号語A'B'間の距離: " + distanceA1B1);
                // System.out.println();
                // }

                // 最良距離を書き換える前に、距離が縮まったかを記録する
                boolean distanceImproved = (bestSearchCount != 0) && (distanceA1B1 < bestDistanceA1B1);

                // 符号語Cの1ビットシンボルの個数と位置を記録
                int[] onebitSymbolPositions = new int[n];
                int onebitSymbolNum = 0;
                int onebitPositionSum = 0;
                for (int i = 0; i < n; i++) {
                    if (Integer.bitCount(codewordC[i]) == 1) {
                        onebitSymbolPositions[onebitSymbolNum] = i;
                        onebitSymbolNum++;
                        onebitPositionSum += i;
                    }
                }
                int[] recordedPositions = Arrays.copyOf(onebitSymbolPositions, onebitSymbolNum);

                // 距離が2t+2以下で末尾の2シンボルがともに1ビットかどうかを判定する
                boolean meetsExitCondition = distanceA1B1 == targetDistance
                        && Integer.bitCount(codewordC[n - 2]) == 1
                        && Integer.bitCount(codewordC[n - 1]) == 1;

                // 距離2以上の候補に対して、従来の採用条件を適用する
                if ((distanceA1B1 >= targetDistance)
                        && (meetsExitCondition
                                || bestSearchCount == 0
                                || distanceA1B1 < bestDistanceA1B1
                                || (distanceA1B1 == bestDistanceA1B1
                                        && onebitSymbolNum > bestOnebitSymbPositions.length)
                                || (distanceA1B1 == bestDistanceA1B1
                                        && onebitSymbolNum == bestOnebitSymbPositions.length
                                        && onebitPositionSum > bestOnebitPositionSum))) {

                    // 採用した候補を記録する
                    bestCodewordB = codewordB;
                    bestSearchCount = searchCount;
                    bestErasurePositions = erasurePositions.clone();
                    bestDistanceA1B1 = distanceA1B1;
                    bestOnebitSymbPositions = recordedPositions;
                    bestOnebitPositionSum = onebitPositionSum;

                    // 採用した候補の2ビットシンボルの位置番号を集める
                    int[] currentTwobitPositions = new int[n];
                    int currentTwobitCount = 0;
                    for (int i = 0; i < n; i++) {
                        if (Integer.bitCount(codewordC[i]) == 2) {
                            currentTwobitPositions[currentTwobitCount] = i;
                            currentTwobitCount++;
                        }
                    }
                    int[] currentRecordedTwobitPositions = Arrays.copyOf(currentTwobitPositions, currentTwobitCount);

                    // 異なるビット数が少ない順に選び、同じビット数なら位置番号が大きいものを優先する
                    int remainingSelections = distanceA1B1;
                    int dotCount = 0;
                    boolean[] dotTargets = new boolean[n];
                    for (int bitCount = 1; bitCount <= 8; bitCount++) {
                        for (int i = n - 1; i >= 0; i--) {
                            if (remainingSelections > 0 && Integer.bitCount(codewordC[i]) == bitCount) {
                                dotTargets[i] = true;
                                dotCount += bitCount;
                                remainingSelections--;
                            }
                        }
                    }
                    java.util.List<Integer> dotTargetPositions = new java.util.ArrayList<>();
                    for (int i = 0; i < n; i++) {
                        if (dotTargets[i]) {
                            dotTargetPositions.add(i);
                        }
                    }

                    // 記録した回の探索結果を表示する
                    System.out.println("探索" + searchCount + "回目");
                    System.out.println("消失位置: " + Arrays.toString(erasurePositions));
                    System.out.println("符号語A'B'間の距離: " + distanceA1B1);
                    // System.out.println("1ビットシンボルの位置番号: " + Arrays.toString(recordedPositions));
                    // System.out.println("2ビットシンボルの位置番号: " +
                    // Arrays.toString(currentRecordedTwobitPositions));
                    System.out.println("ドットを付加するシンボルの位置番号: " + dotTargetPositions);
                    System.out.println("ドットの個数: " + dotCount);
                    System.out.println();

                    // 終了条件を満たした候補は、表示してから探索を終える
                    if (meetsExitCondition) {
                        break;
                    }

                }

                // 距離が縮まった消失数を1個減らして再開
                if ((distanceImproved == true) && (distanceA1B1 > targetDistance) && (erasurePositions.length > 0)) {
                    erasurePositions = new int[erasurePositions.length - 1];
                    for (int i = 0; i < erasurePositions.length; i++) {
                        erasurePositions[i] = n - 1 - i;
                    }
                    continue;
                }

            }

            // 同じ消失点の個数で次の組へ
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
        for (int i = 0; i < n; i++) {
            int difference = GF256.add(codewordA[i], bestCodewordB[i]);
            if (Integer.bitCount(difference) == 2) {
                twobitSymbPositions[twobitSymbCount] = i;
                twobitSymbCount++;
            }
        }
        int[] recordedTwobitSymbPositions = Arrays.copyOf(twobitSymbPositions, twobitSymbCount);

        // 最終的に返す符号語Bの表示
        System.out.println("");
        System.out.println("最良符号語B");
        System.out.println("探索" + bestSearchCount + "回目");
        System.out.println("消失位置: " + java.util.Arrays.toString(bestErasurePositions));
        System.out.println("符号語A'B'間の距離: " + bestDistanceA1B1);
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
