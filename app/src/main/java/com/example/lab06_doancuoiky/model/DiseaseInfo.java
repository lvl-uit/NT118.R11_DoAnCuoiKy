package com.example.lab06_doancuoiky.model;

import java.util.List;

/**
 * Lớp mô hình lưu trữ thông tin chi tiết của từng loại bệnh lá lúa
 * Đọc từ file assets/diseases_info.json
 */
public class DiseaseInfo {
    public String label;
    public String englishName;
    public String vietnameseName;
    public String causeType;
    public int spreadRank;
    public String spreadLevelLabel;
    public String spreadRankText;
    public double severityScore;
    public String symptoms;
    public List<String> recommendedTreatments;
    public List<String> preventionTips;
    public String disclaimer;
}