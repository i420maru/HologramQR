import zxing.LuminanceSource;
import java.awt.image.BufferedImage;

// 画像（BufferedImage）をZXingが読める形式に変換するアダプタークラス
public class BufferedImageLuminanceSource extends LuminanceSource {
    private final BufferedImage image;
    private final int left;
    private final int top;

    public BufferedImageLuminanceSource(BufferedImage image) {
        this(image, 0, 0, image.getWidth(), image.getHeight());
    }

    public BufferedImageLuminanceSource(BufferedImage image, int left, int top, int width, int height) {
        super(width, height);
        this.image = image;
        this.left = left;
        this.top = top;
    }

    // ZXingが「上から y 行目のデータだけ頂戴」と言ってきた時に呼ばれるメソッド
    @Override
    public byte[] getRow(int y, byte[] row) {
        if (y < 0 || y >= getHeight()) {
            throw new IllegalArgumentException("Requested row is outside the image: " + y);
        }
        int width = getWidth();
        if (row == null || row.length < width) {
            row = new byte[width];
        }
        image.getRaster().getDataElements(left, top + y, width, 1, row);
        return row;
    }

    // ZXingが「画像全体のデータを一度に頂戴」と言ってきた時に呼ばれるメソッド
    @Override
    public byte[] getMatrix() {
        int width = getWidth();
        int height = getHeight();
        int area = width * height;
        byte[] matrix = new byte[area];
        image.getRaster().getDataElements(left, top, width, height, matrix);
        return matrix;
    }

    @Override
    public boolean isCropSupported() {
        return true;
    }

    // QRコードの一部だけを切り抜いて解析したい場合に呼ばれるメソッド
    @Override
    public LuminanceSource crop(int left, int top, int width, int height) {
        return new BufferedImageLuminanceSource(image, this.left + left, this.top + top, width, height);
    }

    @Override
    public boolean isRotateSupported() {
        return false;
    }

    @Override
    public LuminanceSource rotateCounterClockwise() {
        return null; // 回転機能は今回不要なので省略
    }
}