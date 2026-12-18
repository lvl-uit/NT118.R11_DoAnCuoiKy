package com.example.lab06_doancuoiky.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import com.example.lab06_doancuoiky.model.ScanHistoryItem;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Quản lý lưu trữ lịch sử nhận diện cục bộ bằng SharedPreferences + JSON
 */
public class HistoryStorage {
    private static final String PREF_NAME = "rice_doctor_history_prefs";
    private static final String KEY_HISTORY = "scan_history_list";

    private final Context context;
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public HistoryStorage(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // Lưu ảnh thumbnail xuống bộ nhớ trong và trả về đường dẫn file
    public String saveThumbnail(Bitmap bitmap) {
        try {
            File dir = new File(context.getFilesDir(), "history");
            if (!dir.exists()) dir.mkdirs();

            String fileName = "scan_" + System.currentTimeMillis() + ".jpg";
            File file = new File(dir, fileName);

            // Thu nhỏ ảnh để tiết kiệm dung lượng bộ nhớ
            Bitmap thumb = Bitmap.createScaledBitmap(bitmap, 400, 400, true);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                thumb.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            }
            return file.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

    // Thêm 1 bản ghi mới lên đầu danh sách
    public void addRecord(Bitmap bitmap, String label, String vietnameseName,
                          float confidence, String spreadLevel, String growthStage) {
        List<ScanHistoryItem> list = getAll();
        String path = saveThumbnail(bitmap);
        ScanHistoryItem item = new ScanHistoryItem(
                UUID.randomUUID().toString(),
                path, label, vietnameseName, confidence, spreadLevel, growthStage,
                System.currentTimeMillis()
        );
        list.add(0, item);
        saveList(list);
    }

    // Lấy toàn bộ danh sách lịch sử
    public List<ScanHistoryItem> getAll() {
        String json = prefs.getString(KEY_HISTORY, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<ScanHistoryItem>>() {}.getType();
        List<ScanHistoryItem> list = gson.fromJson(json, type);
        return list != null ? list : new ArrayList<>();
    }

    // Xóa 1 bản ghi theo ID
    public void deleteById(String id) {
        List<ScanHistoryItem> list = getAll();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                deleteImageFile(list.get(i).imagePath);
                list.remove(i);
                break;
            }
        }
        saveList(list);
    }

    // Xóa toàn bộ lịch sử
    public void clearAll() {
        for (ScanHistoryItem item : getAll()) {
            deleteImageFile(item.imagePath);
        }
        prefs.edit().remove(KEY_HISTORY).apply();
    }

    private void deleteImageFile(String path) {
        if (path != null && !path.isEmpty()) {
            File file = new File(path);
            if (file.exists()) file.delete();
        }
    }

    private void saveList(List<ScanHistoryItem> list) {
        prefs.edit().putString(KEY_HISTORY, gson.toJson(list)).apply();
    }
}