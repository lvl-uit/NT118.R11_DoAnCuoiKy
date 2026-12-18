package com.example.lab06_doancuoiky.data;

import android.content.Context;

import com.example.lab06_doancuoiky.model.DiseaseInfo;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kho dữ liệu kiến thức miền về 6 nhóm bệnh lá lúa (đọc offline từ JSON)
 */
public class DiseaseKnowledgeRepository {
    private final List<DiseaseInfo> diseaseList = new ArrayList<>();
    private final Map<String, DiseaseInfo> diseaseMap = new HashMap<>();

    public DiseaseKnowledgeRepository(Context context) {
        loadFromAssets(context);
    }

    private void loadFromAssets(Context context) {
        try (InputStream is = context.getAssets().open("diseases_info.json");
             InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            Type listType = new TypeToken<List<DiseaseInfo>>() {}.getType();
            List<DiseaseInfo> loaded = new Gson().fromJson(reader, listType);
            if (loaded != null) {
                diseaseList.addAll(loaded);
                for (DiseaseInfo info : loaded) {
                    diseaseMap.put(info.label.toLowerCase(), info);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Tra cứu thông tin bệnh theo nhãn từ mô hình AI
    public DiseaseInfo getByLabel(String label) {
        if (label == null) return null;
        return diseaseMap.get(label.toLowerCase().trim());
    }

    // Lấy danh sách 6 nhóm sắp xếp theo thứ hạng lây lan (#1 -> #5, cuối cùng là lá khỏe)
    public List<DiseaseInfo> getRankedDiseases() {
        List<DiseaseInfo> sorted = new ArrayList<>(diseaseList);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.spreadRank, b.spreadRank));
        return sorted;
    }
}