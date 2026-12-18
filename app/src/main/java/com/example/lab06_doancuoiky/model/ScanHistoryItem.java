package com.example.lab06_doancuoiky.model;

/**
 * Lớp mô hình lưu trữ 1 bản ghi lịch sử nhận diện
 */
public class ScanHistoryItem {
    public String id;
    public String imagePath;       // Đường dẫn ảnh lưu cục bộ trong filesDir
    public String label;           // Nhãn tiếng Anh (dùng để tra cứu lại thông tin bệnh)
    public String vietnameseName;  // Tên tiếng Việt hiển thị nhanh
    public float confidence;       // Độ tin cậy (0.0 -> 1.0)
    public String spreadLevel;     // Mức độ lây lan
    public String growthStage;     // Giai đoạn sinh trưởng của lúa (nếu có chọn)
    public long timestamp;         // Thời gian quét (milliseconds)

    public ScanHistoryItem(String id, String imagePath, String label, String vietnameseName,
                           float confidence, String spreadLevel, String growthStage, long timestamp) {
        this.id = id;
        this.imagePath = imagePath;
        this.label = label;
        this.vietnameseName = vietnameseName;
        this.confidence = confidence;
        this.spreadLevel = spreadLevel;
        this.growthStage = growthStage;
        this.timestamp = timestamp;
    }
}