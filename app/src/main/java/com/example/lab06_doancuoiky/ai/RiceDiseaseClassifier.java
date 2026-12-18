package com.example.lab06_doancuoiky.ai;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bộ phân loại bệnh lá lúa chạy offline bằng TensorFlow Lite (MobileNetV2)
 */
public class RiceDiseaseClassifier {
    private static final String MODEL_FILE = "rice_disease_model.tflite";
    private static final String LABELS_FILE = "labels.txt";
    private static final int INPUT_SIZE = 224;

    private final Interpreter interpreter;
    private final List<String> labels;

    // Kết quả dự đoán cho từng lớp
    public static class LabelScore {
        public final String label;
        public final float score;

        public LabelScore(String label, float score) {
            this.label = label;
            this.score = score;
        }
    }

    // Kết quả tổng hợp trả về cho UI
    public static class ClassificationResult {
        public final String topLabel;
        public final float topConfidence;
        public final List<LabelScore> allScores; // Đã sắp xếp giảm dần theo xác suất

        public ClassificationResult(String topLabel, float topConfidence, List<LabelScore> allScores) {
            this.topLabel = topLabel;
            this.topConfidence = topConfidence;
            this.allScores = allScores;
        }
    }

    public RiceDiseaseClassifier(Context context) throws IOException {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4); // Tận dụng 4 luồng CPU cho suy luận nhanh hơn
        this.interpreter = new Interpreter(loadModelFile(context), options);
        this.labels = loadLabels(context);
    }

    // Đọc file .tflite từ thư mục assets dưới dạng MappedByteBuffer
    private MappedByteBuffer loadModelFile(Context context) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(MODEL_FILE);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    // Đọc danh sách 6 nhãn từ assets/labels.txt
    private List<String> loadLabels(Context context) throws IOException {
        List<String> labelList = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(LABELS_FILE)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    labelList.add(line.trim());
                }
            }
        }
        return labelList;
    }

    /**
     * Chạy suy luận AI trên ảnh đầu vào (nên gọi trên luồng nền)
     */
    public ClassificationResult classify(Bitmap bitmap) {
        // 1. Resize ảnh về đúng kích thước 224x224
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);

        // 2. Chuyển Bitmap sang ByteBuffer kiểu FLOAT32 (1, 224, 224, 3)
        // Giữ nguyên dải giá trị 0f..255f vì model MobileNetV2 đã tích hợp sẵn lớp chuẩn hóa bên trong
        ByteBuffer inputBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        inputBuffer.order(ByteOrder.nativeOrder());

        int[] intValues = new int[INPUT_SIZE * INPUT_SIZE];
        resized.getPixels(intValues, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);

        for (int pixel : intValues) {
            float r = (pixel >> 16) & 0xFF;
            float g = (pixel >> 8) & 0xFF;
            float b = pixel & 0xFF;
            inputBuffer.putFloat(r);
            inputBuffer.putFloat(g);
            inputBuffer.putFloat(b);
        }

        // 3. Chạy suy luận với output tensor (1, 6)
        float[][] output = new float[1][labels.size()];
        interpreter.run(inputBuffer, output);

        // 4. Gom kết quả và sắp xếp giảm dần theo xác suất
        List<LabelScore> scores = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            scores.add(new LabelScore(labels.get(i), output[0][i]));
        }
        Collections.sort(scores, (a, b) -> Float.compare(b.score, a.score));

        LabelScore top = scores.get(0);
        return new ClassificationResult(top.label, top.score, scores);
    }

    public void close() {
        interpreter.close();
    }
}