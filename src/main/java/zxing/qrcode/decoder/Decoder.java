/*
 * Copyright 2007 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package zxing.qrcode.decoder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

import zxing.ChecksumException;
import zxing.DecodeHintType;
import zxing.FormatException;
import zxing.common.BitMatrix;
import zxing.common.DecoderResult;
import zxing.common.reedsolomon.GenericGF;
import zxing.common.reedsolomon.ReedSolomonDecoder;
import zxing.common.reedsolomon.ReedSolomonException;

/**
 * <p>
 * The main class which implements QR Code decoding -- as opposed to locating
 * and extracting
 * the QR Code from an image.
 * </p>
 *
 * @author Sean Owen
 */
public final class Decoder {

  private final ReedSolomonDecoder rsDecoder;

  public Decoder() {
    rsDecoder = new ReedSolomonDecoder(GenericGF.QR_CODE_FIELD_256);
  }

  public DecoderResult decode(boolean[][] image) throws ChecksumException, FormatException {
    return decode(image, null);
  }

  public DecoderResult decode(boolean[][] image, Map<DecodeHintType, ?> hints)
      throws ChecksumException, FormatException {
    int dimension = image.length;
    BitMatrix bits = new BitMatrix(dimension);
    for (int i = 0; i < dimension; i++) {
      for (int j = 0; j < dimension; j++) {
        if (image[i][j]) {
          bits.set(j, i);
        }
      }
    }
    return decode(bits, hints);
  }

  public DecoderResult decode(BitMatrix bits) throws ChecksumException, FormatException {
    return decode(bits, null);
  }

  public DecoderResult decode(BitMatrix bits, Map<DecodeHintType, ?> hints)
      throws FormatException, ChecksumException {

    BitMatrixParser parser = new BitMatrixParser(bits);
    FormatException fe = null;
    ChecksumException ce = null;
    try {
      return decode(parser, hints);
    } catch (FormatException e) {
      fe = e;
    } catch (ChecksumException e) {
      ce = e;
    }

    try {
      parser.remask();
      parser.setMirror(true);
      parser.readVersion();
      parser.readFormatInformation();
      parser.mirror();

      DecoderResult result = decode(parser, hints);
      result.setOther(new QRCodeDecoderMetaData(true));
      return result;
    } catch (FormatException | ChecksumException e) {
      if (fe != null) {
        throw fe;
      }
      if (ce != null) {
        throw ce;
      }
      throw e;
    }
  }

  private DecoderResult decode(BitMatrixParser parser, Map<DecodeHintType, ?> hints)
      throws FormatException, ChecksumException {
    CorrectionDebugger.clearLog();
    Version version = parser.readVersion();
    zxing.qrcode.decoder.FormatInformation formatInfo = parser.readFormatInformation();
    ErrorCorrectionLevel ecLevel = formatInfo.getErrorCorrectionLevel();

    byte[] codewords = parser.readCodewords();
    DataBlock[] dataBlocks = DataBlock.getDataBlocks(codewords, version, ecLevel);

    int totalBytes = 0;
    for (DataBlock dataBlock : dataBlocks) {
      totalBytes += dataBlock.getNumDataCodewords();
    }
    byte[] resultBytes = new byte[totalBytes];
    int resultOffset = 0;

    int errorsCorrected = 0;

    // ★追加: 全ての符号語（訂正前と訂正後）を保持するためのストリーム
    ByteArrayOutputStream allCodewordsStream = new ByteArrayOutputStream();
    ByteArrayOutputStream allCodewordsBeforeStream = new ByteArrayOutputStream();

    // ★追加: ブロック情報のカウンタ
    int groupCount = 1;
    int blockCount = 1;
    int lastDataCodewords = -1;

    for (DataBlock dataBlock : dataBlocks) {
      byte[] codewordBytes = dataBlock.getCodewords();
      int numDataCodewords = dataBlock.getNumDataCodewords();

      // グループとブロックのカウント処理（同じサイズのブロックが続く間は同じグループ）
      if (lastDataCodewords != -1 && lastDataCodewords != numDataCodewords) {
        groupCount++;
        blockCount = 1;
      }
      lastDataCodewords = numDataCodewords;

      // 訂正前の符号語をコピーして保存
      byte[] codewordBytesBefore = codewordBytes.clone();

      // 引数に groupCount と blockCount を追加して訂正を実行
      errorsCorrected += correctErrors(codewordBytes, numDataCodewords, groupCount, blockCount);

      // ブロック数をインクリメント
      blockCount++;

      // データ部分のみを抽出して結果にまとめる
      for (int i = 0; i < numDataCodewords; i++) {
        resultBytes[resultOffset++] = codewordBytes[i];
      }

      // RSBlockViewer で比較できるように、ブロック単位で結合していく
      try {
        allCodewordsStream.write(codewordBytes);
        allCodewordsBeforeStream.write(codewordBytesBefore);
      } catch (IOException e) {
        // ByteArrayOutputStream では発生しない
      }
    }

    // デコードの実行
    DecoderResult result = DecodedBitStreamParser.decode(resultBytes, version, ecLevel, hints);
    result.setErrorsCorrected(errorsCorrected);

    // ★追加: DecoderResult に訂正前後のすべての符号語をセット
    result.setAllCodewords(allCodewordsStream.toByteArray(), allCodewordsBeforeStream.toByteArray());

    result.setMaskPattern(formatInfo.getDataMask());
    return result;
  }

  // ★変更: 引数に groupNumber, blockNumber を追加
  private int correctErrors(byte[] codewordBytes, int numDataCodewords, int groupNumber, int blockNumber)
      throws ChecksumException {
    int numCodewords = codewordBytes.length;
    int[] codewordsInts = new int[numCodewords];
    for (int i = 0; i < numCodewords; i++) {
      codewordsInts[i] = codewordBytes[i] & 0xFF;
    }

    // ★追加: 訂正前の状態を保持
    int[] originalInts = codewordsInts.clone();

    int errorsCorrected = 0;
    try {
      // ★変更: ReedSolomonDecoder.decodeWithECCount を呼び出す
      errorsCorrected = rsDecoder.decodeWithECCount(codewordsInts, numCodewords - numDataCodewords);
    } catch (ReedSolomonException ignored) {
      throw ChecksumException.getChecksumInstance();
    }

    // ★追加: CorrectionDebugger を呼び出して誤りの訂正結果を記録する
    CorrectionDebugger.printCorrectionSummary(groupNumber, blockNumber, codewordBytes.length, numDataCodewords, originalInts, codewordsInts);

    // 訂正後のデータを元の byte 配列に書き戻す
    for (int i = 0; i < numDataCodewords; i++) {
      codewordBytes[i] = (byte) codewordsInts[i];
    }

    // ECC（誤り訂正コード）部分も一応書き戻しておく（全コード表示用）
    for (int i = numDataCodewords; i < numCodewords; i++) {
      codewordBytes[i] = (byte) codewordsInts[i];
    }

    return errorsCorrected;
  }
}