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
        int version = 2;
        String ecLevel = "L";
        String dataA = "https://www.aaaaaaaaaaaaaaa";
        String dataB = "https://www.bbbbaaaaaaaaaaa";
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

        // 探索ループ
        int[] codewordB = CodewordSearch.codewordSearch(codewordA, informationCodeB, n, k, k1, t);

        // 符号語Cを生成
        int[] codewordC = new int[n];
        for (int i = 0; i < n; i++) {
            codewordC[i] = GF256.add(codewordA[i], codewordB[i]);
        }

        // AとBで値が異なるシンボルの個数を数える
        int distanceAB = 0;
        for (int i = 0; i < n; i++) {
            if (codewordC[i] != 0) {
                distanceAB++;
            }
        }

        // 置換せずに残す位置を決める
        int remainingCount = distanceAB - 2 * t;
        boolean[] keepPositions = new boolean[n];
        for (int bitCount = 1; bitCount <= 8; bitCount++) {
            for (int i = n - 1; i >= 0; i--) {
                if (remainingCount > 0 && Integer.bitCount(codewordC[i]) == bitCount) {
                    keepPositions[i] = true;
                    remainingCount--;
                }
            }
        }
        java.util.List<Integer> keptPositionNumbers = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (keepPositions[i]) {
                keptPositionNumbers.add(i);
            }
        }
        System.out.println("置換せずに残す位置: " + keptPositionNumbers);

        // 符号語Aからtシンボルを符号語Bのものに置換する
        int[] codewordAPrime = codewordA.clone();
        int substitutionsNum = 0;
        for (int i = 0; i < n && substitutionsNum < t; i++) {
            if (codewordA[i] != codewordB[i] && !keepPositions[i]) {
                codewordAPrime[i] = codewordB[i];
                substitutionsNum++;
            }
        }
        printHexSymbols("系列A'", codewordAPrime);

        // 残すシンボルのドットにする対象モジュール位置番号を集める
        List<Integer> redBitIndices = new ArrayList<>();
        for (int i = 0; i < keptPositionNumbers.size(); i++) {
            int position = keptPositionNumbers.get(i);
            for (int offset = 0; offset < 8; offset++) {
                if (((codewordC[position] >>> (7 - offset)) & 1) == 1) {
                    redBitIndices.add(8 * position + offset);
                }
            }
        }

        // 系列A'をQRコード画像にする
        saveQrImage(codewordAPrime, qrVersion, qrEcLevel, "QRCode.png", redBitIndices, false);
        saveQrImage(codewordAPrime, qrVersion, qrEcLevel, "QRCodeDots.png", redBitIndices, true);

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

    // 指定したビットの位置に赤枠を付けてQR画像を保存する関数
    static void saveQrImage(int[] codeword, Version version, ErrorCorrectionLevel ecLevel, String outputPath,
            List<Integer> redBitIndices, boolean drawDots) {
        // 系列A'を先頭から1コード語ずつ、8ビットの列に変換する
        BitArray bits = new BitArray();
        for (int symbol : codeword) {
            bits.appendBits(symbol & 0xFF, 8);
        }

        // QR行列の一辺と、最良のマスク候補を記録する変数を用意する
        int dimension = version.getDimensionForVersion();
        int minPenalty = Integer.MAX_VALUE;
        ByteMatrix bestMatrix = null;
        int bestMask = -1;

        try {
            // 8種類のマスクを試し、ペナルティが最小の行列を残す
            for (int mask = 0; mask < 8; mask++) {
                ByteMatrix matrix = new ByteMatrix(dimension, dimension);
                MatrixUtil.buildMatrix(bits, ecLevel, version, mask, matrix);
                int penalty = MaskUtil.calculateMaskPenalty(matrix);

                if (penalty < minPenalty) {
                    minPenalty = penalty;
                    bestMatrix = matrix;
                    bestMask = mask;
                }
            }

            // 四辺に4モジュール分の余白を確保し、画像全体を白で塗る
            int margin = 4;
            int scale = 15;
            int imageSize = (dimension + 2 * margin) * scale;
            BufferedImage image = new BufferedImage(imageSize, imageSize, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, imageSize, imageSize);

                // 黒モジュールを8×8ピクセルの正方形として描く
                graphics.setColor(Color.BLACK);
                for (int y = 0; y < dimension; y++) {
                    for (int x = 0; x < dimension; x++) {
                        if (bestMatrix.get(x, y) == 1) {
                            graphics.fillRect((x + margin) * scale, (y + margin) * scale, scale, scale);
                        }
                    }
                }
                // ビット番号からQR行列上の座標を参照できるようにする
                List<int[]> bitPositions = buildBitPositionMap(version, ecLevel, bestMask);
                
                // ドットについての設定
                int dotSize = 3;
                int dotInset = (scale - dotSize) / 2;

                for (int i = 0; i < redBitIndices.size(); i++) {
                    int bitIndex = redBitIndices.get(i);
                    int[] position = bitPositions.get(bitIndex);
                    int px = (position[0] + margin) * scale;
                    int py = (position[1] + margin) * scale;
                    
                    // 出力する画像に応じて対象モジュールを黒ドットまたは赤枠で書く
                    if(drawDots == true){

                        // ドットを黒で書く
                        int shiftX = 1;
                        if(bestMatrix.get(position[0], position[1]) == 1){
                            shiftX = -1;
                        }

                        // 対象モジュール全体を白で塗り、縦方向は中央のまま黒ドットを置く
                        graphics.setColor(Color.WHITE);
                        graphics.fillRect(px, py, scale, scale);
                        graphics.setColor(Color.BLACK);
                        graphics.fillRect(px + dotInset + shiftX, py + dotInset, dotSize, dotSize);
                    } else{
                        // モジュールの外周に赤枠を描く
                        graphics.setColor(Color.RED);
                        graphics.drawRect(px, py, scale - 1, scale - 1);
                    }
                }
            } finally {
                // 描画に使ったリソースを解放する
                graphics.dispose();
            }

            // 画像をPNGで保存する
            if (!ImageIO.write(image, "PNG", new File(outputPath))) {
                throw new java.io.IOException("PNG形式で書き込めませんでした。");
            }
        } catch (zxing.WriterException | java.io.IOException e) {
            // QR行列の生成やファイルの書き込みに失敗した場合は、保存先を添えて伝える
            throw new IllegalStateException("QR画像を保存できませんでした: " + outputPath, e);
        }
    }

    // データビットの並び順に、QR行列上の座標を記録する関数
    static List<int[]> buildBitPositionMap(Version version, ErrorCorrectionLevel ecLevel, int maskPattern)
            throws zxing.WriterException {
        // 機能パターンを配置し、データを置ける位置を未設定のまま残す
        int dimension = version.getDimensionForVersion();
        ByteMatrix functionMatrix = new ByteMatrix(dimension, dimension);
        MatrixUtil.buildFunctionPatterns(version, ecLevel, maskPattern, functionMatrix);

        // 右下から出発し、2列ずつ上下交互に走査する
        List<int[]> positions = new ArrayList<>();
        int direction = -1;
        int x = dimension - 1;
        int y = dimension - 1;
        while (x > 0) {
            // 縦方向のタイミングパターンがある列を飛ばす
            if (x == 6) {
                x--;
            }

            // 各行で右の列から調べ、未設定の位置だけを記録する
            while (y >= 0 && y < dimension) {
                for (int i = 0; i < 2; i++) {
                    int column = x - i;
                    if (functionMatrix.get(column, y) == -1) {
                        positions.add(new int[] { column, y });
                    }
                }
                y += direction;
            }

            // 次の2列に移り、走査方向を反転する
            direction = -direction;
            y += direction;
            x -= 2;
        }
        return positions;
    }

}