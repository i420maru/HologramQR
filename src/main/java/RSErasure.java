// ユークリッド復号法
// リード・ソロモン符号の消失誤り訂正（消失位置が既知の場合）

public class RSErasure {

    // ------------------------------------------------------------------
    // メインのメソッド: 消失誤り訂正を実行して復元した n シンボルを返す
    //
    // receivedWord : 長さ n の配列。既知シンボルを格納、消失位置は 0
    // n : 符号長
    // syndNum : シンドローム数（= 消失点の個数 = n-k）
    // erasurePositions: 消失位置の配列
    // ------------------------------------------------------------------
    public static int[] decodeWithErasures(int[] receivedWord, int n, int syndNum, int[] erasurePositions) {

        // 訂正可能をを確認する
        if (receivedWord.length != n || erasurePositions.length > syndNum) {
            throw new IllegalArgumentException("受信語の長さ、または消失位置の個数が不正です");
        }

        // 入力を複製し簡潔な名前の変数にする
        int[] E = erasurePositions;
        int m = E.length;
        int[] r = receivedWord.clone();

        // シンドロームの計算
        int[] syndromes = new int[syndNum];
        for (int ell = 0; ell < syndNum; ell++) {
            int evaluationPoint = GF256.alphaPow(ell);
            int value = 0;

            for (int i = 0; i < n; i++) {
                value = GF256.add(GF256.mul(value, evaluationPoint), r[i]);
            }

            syndromes[ell] = value;
        }

        // 消失位置多項式を計算
        int[] locator = new int[m + 1];
        locator[0] = 1;
        for (int j = 0; j < m; j++) {
            int positionValue = GF256.alphaPow(n - 1 - E[j]);
            for (int degree = j + 1; degree >= 1; degree--) {
                int term = GF256.mul(positionValue, locator[degree - 1]);
                locator[degree] = GF256.add(locator[degree], term);
            }
        }

        // 誤り評価多項式 Ω(x) = シンドローム多項式 × 消失位置多項式 を計算
        int[] omega = new int[syndNum];
        for (int i = 0; i < syndromes.length; i++) {
            for (int j = 0; j < locator.length && i + j < syndNum; j++) {
                int degree = i + j;
                int term = GF256.mul(syndromes[i], locator[j]);
                omega[degree] = GF256.add(omega[degree], term);
            }
        }

        // 多項式を表示
        // printPolynomial("シンドローム多項式 S(x)", syndromes);
        // printPolynomial("消失位置多項式 Λ(x)", locator);
        // printPolynomial("誤り評価多項式 Ω(x)", omega);
        // System.out.println();

        // // 誤り評価多項式の x^m 以上の係数を確認し、復号できない組を除外する
        // for(int degree = m; degree < syndNum; degree++){
        //     if(omega[degree] != 0){
        //         return null;
        //     }
        // }

        // 誤り評価多項式と消失位置多項式の形式微分を使って、各消失位置の値を求める
        int[] locatorDerivative = new int[locator.length - 1];
        for (int degree = 1; degree < locator.length; degree += 2) {
            locatorDerivative[degree - 1] = locator[degree];
        }
        int[] erasureValues = new int[m];
        for (int j = 0; j < m; j++) {
            int positionValue = GF256.alphaPow(n - 1 - E[j]);
            int evaluationPoint = GF256.inv(positionValue);

            // ホーナー法で Ω(X_j の逆元) を求める
            int omegaValue = 0;
            for (int degree = omega.length - 1; degree >= 0; degree--) {
                omegaValue = GF256.add(GF256.mul(omegaValue, evaluationPoint), omega[degree]);
            }

            // ホーナー法で Λ'(X_j の逆元) を求める
            int derivativeValue = 0;
            for (int degree = locatorDerivative.length - 1; degree >= 0; degree--) {
                derivativeValue = GF256.add(GF256.mul(derivativeValue, evaluationPoint), locatorDerivative[degree]);
            }

            // 形式微分の評価値の逆元を掛けて除算し、位置値 X_j を掛ける
            int quotient = GF256.mul(omegaValue, GF256.inv(derivativeValue));
            erasureValues[j] = GF256.mul(positionValue, quotient);
        }

        // 求めた値を消失位置に埋め戻す
        for (int j = 0; j < m; j++) {
            r[E[j]] = erasureValues[j];
        }

        // 復元後のシンドロームを再計算し、0 でない値があれば例外を投げる
        for (int ell = 0; ell < syndNum; ell++) {
            int evaluationPoint = GF256.alphaPow(ell);
            int value = 0;

            for (int i = 0; i < n; i++) {
                value = GF256.add(GF256.mul(value, evaluationPoint), r[i]);
            }

            if (value != 0) {
                // System.out.println("消失訂正に失敗しました。非ゼロのシンドロームの添字: " + ell);
                return null;
            }
        }

        // 復元した符号語を返す
        return r;
    }

    // 多項式表示用メソッド
    static void printPolynomial(String label, int[] coefficient) {

        // 係数の配列を定数項から順に読む
        String expression = "";
        for (int degree = 0; degree < coefficient.length; degree++) {
            if (coefficient[degree] == 0) {
                continue;
            }

            // 係数をαのべき乗表現に変換する
            int index = 0;
            while (GF256.alphaPow(index) != coefficient[degree]) {
                index++;
            }
            String term = "α^" + index;

            // 定数港以外ではxのべき乗をつける
            if (degree == 1) {
                term += "x";
            } else if (degree > 1) {
                term += "x^" + degree;
            }
            if (!expression.isEmpty()) {
                expression += " + ";
            }
            expression += term;
        }

        // 全係数がゼロの場合は、式を 0 と表示する
        if (expression.isEmpty()) {
            expression = "0";
        }
        System.out.println(label + " = " + expression);
    }

}
