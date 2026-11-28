public class ModeDecoder {

    /**
     * モード指示子(4bit整数)を受け取り、対応するモード名を返す
     */
    public static String getModeName(int modeIndicator) {
        switch (modeIndicator) {
            case 0x1: return "数字モード (Numeric)";
            case 0x2: return "英数字モード (Alphanumeric)";
            case 0x4: return "8bitバイトモード (Byte)";
            case 0x8: return "漢字モード (Kanji)";
            case 0x3: return "構造的連接 (Structured Append)";
            case 0x7: return "ECIモード (Extended Channel Interpretation)";
            case 0x5: return "FNC1 (1番目の位置)";
            case 0x9: return "FNC1 (2番目の位置)";
            case 0x0: return "終端パターン (Terminator)";
            default:  return "不明/その他のモード (" + modeIndicator + ")";
        }
    }
}