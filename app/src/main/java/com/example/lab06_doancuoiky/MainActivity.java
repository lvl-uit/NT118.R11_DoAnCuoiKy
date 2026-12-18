package com.example.lab06_doancuoiky;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.lab06_doancuoiky.ai.RiceDiseaseClassifier;
import com.example.lab06_doancuoiky.data.DiseaseKnowledgeRepository;
import com.example.lab06_doancuoiky.data.HistoryStorage;
import com.example.lab06_doancuoiky.databinding.ActivityMainBinding;
import com.example.lab06_doancuoiky.databinding.DialogDiseaseDetailBinding;
import com.example.lab06_doancuoiky.model.DiseaseInfo;
import com.example.lab06_doancuoiky.model.ScanHistoryItem;
import com.example.lab06_doancuoiky.ui.HistoryAdapter;
import com.example.lab06_doancuoiky.ui.RankingAdapter;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private RiceDiseaseClassifier classifier;
    private DiseaseKnowledgeRepository knowledgeRepo;
    private HistoryStorage historyStorage;
    private HistoryAdapter historyAdapter;

    // Luồng nền chạy AI để không làm đơ giao diện
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor();

    private Uri cameraImageUri;
    private DiseaseInfo currentDetectedDisease;
    private String selectedHistoryFilter = "Tất cả";

    // Trình chọn ảnh từ thư viện
    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processImageUri(uri);
                }
            });

    // Trình chụp ảnh từ Camera
    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && cameraImageUri != null) {
                    processImageUri(cameraImageUri);
                }
            });

    // Xin quyền Camera khi người dùng bấm nút Chụp ảnh
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    openCamera();
                } else {
                    Toast.makeText(this, "Cần cấp quyền Camera để chụp ảnh lá lúa", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 1. Khởi tạo tầng dữ liệu & mô hình AI
        knowledgeRepo = new DiseaseKnowledgeRepository(this);
        historyStorage = new HistoryStorage(this);
        try {
            classifier = new RiceDiseaseClassifier(this);
        } catch (Exception e) {
            Toast.makeText(this, "Lỗi nạp mô hình AI: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }

        // 2. Thiết lập 4 Tab & các sự kiện
        setupBottomNavigation();
        setupScanTab();
        setupRankingTab();
        setupToolsTab();
        setupHistoryTab();

        // Nút thông tin / hướng dẫn trên Top App Bar
        binding.btnAppInfo.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Về Rice Doctor AI")
                .setMessage("Ứng dụng nhận diện 6 nhóm tình trạng/bệnh lá lúa chạy offline bằng MobileNetV2 (.tflite).\n\n" +
                        "• Chụp cận cảnh rõ vết bệnh trong điều kiện đủ sáng.\n" +
                        "• Kết quả & gợi ý thuốc chỉ mang tính tham khảo học tập; hãy liên hệ cán bộ BVTV địa phương trước khi phun thuốc.")
                .setPositiveButton("Đã hiểu", null)
                .show());
    }

    // ==================== ĐIỀU HƯỚNG 4 TAB ====================
    private void setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener(item -> {
            binding.tabScan.setVisibility(View.GONE);
            binding.tabRanking.setVisibility(View.GONE);
            binding.tabTools.setVisibility(View.GONE);
            binding.tabHistory.setVisibility(View.GONE);

            int id = item.getItemId();
            if (id == R.id.nav_scan) {
                binding.tabScan.setVisibility(View.VISIBLE);
            } else if (id == R.id.nav_ranking) {
                binding.tabRanking.setVisibility(View.VISIBLE);
            } else if (id == R.id.nav_tools) {
                binding.tabTools.setVisibility(View.VISIBLE);
            } else if (id == R.id.nav_history) {
                binding.tabHistory.setVisibility(View.VISIBLE);
                refreshHistoryList();
            }
            return true;
        });
    }

    // ==================== TAB 1: QUÉT BỆNH ====================
    private void setupScanTab() {
        binding.btnPickGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        binding.btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        // Chuyển đổi giữa tab Thuốc tham khảo và Canh tác phòng ngừa
        binding.tabTreatmentMode.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                updateTreatmentText(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        // Cập nhật lưu ý giai đoạn lúa nếu người dùng đổi Chip sau khi quét
        binding.chipGroupStage.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (currentDetectedDisease != null) {
                binding.tvStageNote.setText(getGrowthStageAdvice(getSelectedGrowthStage()));
            }
        });
    }

    private void openCamera() {
        try {
            File imageDir = new File(getCacheDir(), "images");
            if (!imageDir.exists()) imageDir.mkdirs();
            File photoFile = new File(imageDir, "capture_" + System.currentTimeMillis() + ".jpg");
            cameraImageUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photoFile);
            cameraLauncher.launch(cameraImageUri);
        } catch (Exception e) {
            Toast.makeText(this, "Không thể mở Camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // Đọc ảnh, tự xoay đúng chiều (ExifInterface) và chạy AI trên luồng nền
    private void processImageUri(Uri uri) {
        if (classifier == null) {
            Toast.makeText(this, "Mô hình AI chưa sẵn sàng", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.loadingOverlay.setVisibility(View.VISIBLE);
        binding.tvPlaceholder.setVisibility(View.GONE);

        aiExecutor.execute(() -> {
            try {
                Bitmap bitmap = loadCorrectlyOrientedBitmap(uri);
                if (bitmap == null) {
                    runOnUiThread(() -> {
                        binding.loadingOverlay.setVisibility(View.GONE);
                        Toast.makeText(this, "Không thể đọc ảnh đã chọn", Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                // Hiển thị ảnh xem trước
                runOnUiThread(() -> binding.ivPreview.setImageBitmap(bitmap));

                // Chạy suy luận AI offline
                RiceDiseaseClassifier.ClassificationResult result = classifier.classify(bitmap);
                DiseaseInfo info = knowledgeRepo.getByLabel(result.topLabel);

                // Tự động lưu vào lịch sử cục bộ
                String stage = getSelectedGrowthStage();
                String viName = info != null ? info.vietnameseName : result.topLabel;
                String spreadLabel = info != null ? info.spreadLevelLabel : "Chưa rõ";
                historyStorage.addRecord(bitmap, result.topLabel, viName, result.topConfidence, spreadLabel, stage);

                // Cập nhật kết quả lên giao diện chính
                runOnUiThread(() -> {
                    binding.loadingOverlay.setVisibility(View.GONE);
                    displayPredictionResult(result, info);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    binding.loadingOverlay.setVisibility(View.GONE);
                    Toast.makeText(this, "Lỗi phân tích ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    // Xử lý xoay ảnh chụp từ Camera về đúng chiều bằng ExifInterface
    private Bitmap loadCorrectlyOrientedBitmap(Uri uri) throws Exception {
        Bitmap bitmap;
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(is);
        }
        if (bitmap == null) return null;

        int rotation = 0;
        try (InputStream exifStream = getContentResolver().openInputStream(uri)) {
            if (exifStream != null) {
                ExifInterface exif = new ExifInterface(exifStream);
                int orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (orientation == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
            }
        }

        if (rotation == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(rotation);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    private void displayPredictionResult(RiceDiseaseClassifier.ClassificationResult result, DiseaseInfo info) {
        currentDetectedDisease = info;
        binding.cardResult.setVisibility(View.VISIBLE);
        binding.cardTreatment.setVisibility(View.VISIBLE);

        // Cảnh báo nếu độ tin cậy < 65%
        binding.tvLowConfidenceWarning.setVisibility(
                result.topConfidence < 0.65f ? View.VISIBLE : View.GONE);

        String title = info != null
                ? info.englishName + " (" + info.vietnameseName + ")"
                : result.topLabel;
        binding.tvResultTitle.setText(title);
        binding.tvResultConfidence.setText(String.format(
                Locale.getDefault(), "Độ tin cậy: %.2f%%", result.topConfidence * 100f));

        if (info != null) {
            binding.tvResultBadges.setText(String.format(
                    Locale.getDefault(),
                    "%s  |  Nguy hại: %.1f/5.0",
                    info.spreadRankText, info.severityScore
            ));
            int riskColor = info.spreadRank == 1 ? R.color.risk_very_high
                    : (info.spreadRank == 2 ? R.color.risk_high
                    : (info.spreadRank <= 4 ? R.color.risk_medium : R.color.risk_low));
            binding.tvResultBadges.setTextColor(ContextCompat.getColor(this, riskColor));

            binding.tvStageNote.setText(getGrowthStageAdvice(getSelectedGrowthStage()));
            binding.tvSymptoms.setText(info.symptoms);
            binding.tvDisclaimer.setText(info.disclaimer);

            // Hiển thị nội dung theo tab đang chọn (mặc định tab 0: Thuốc tham khảo)
            updateTreatmentText(binding.tabTreatmentMode.getSelectedTabPosition());
        }

        // Vẽ thanh tiến trình phân bố xác suất Top 3
        binding.layoutTopScores.removeAllViews();
        int count = Math.min(3, result.allScores.size());
        for (int i = 0; i < count; i++) {
            RiceDiseaseClassifier.LabelScore ls = result.allScores.get(i);
            DiseaseInfo d = knowledgeRepo.getByLabel(ls.label);
            String labelDisplay = d != null ? d.vietnameseName : ls.label;

            TextView tv = new TextView(this);
            tv.setText(String.format(Locale.getDefault(), "%s: %.1f%%", labelDisplay, ls.score * 100f));
            tv.setTextSize(13f);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(100);
            pb.setProgress(Math.round(ls.score * 100f));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = 12;
            pb.setLayoutParams(params);

            binding.layoutTopScores.addView(tv);
            binding.layoutTopScores.addView(pb);
        }
    }

    private void updateTreatmentText(int tabPosition) {
        if (currentDetectedDisease == null) return;
        List<String> lines = (tabPosition == 0)
                ? currentDetectedDisease.recommendedTreatments
                : currentDetectedDisease.preventionTips;
        binding.tvTreatmentContent.setText(formatBulletList(lines));
    }

    private String getSelectedGrowthStage() {
        int id = binding.chipGroupStage.getCheckedChipId();
        if (id == R.id.chipStage2) return "Làm đòng / Trổ bông";
        if (id == R.id.chipStage3) return "Chín sữa / Chín sáp";
        return "Mạ / Đẻ nhánh";
    }

    private String getGrowthStageAdvice(String stage) {
        if (stage.contains("Làm đòng")) {
            return "Lưu ý giai đoạn Làm đòng / Trổ bông: Đây là thời điểm nhạy cảm nhất với đạo ôn và khô vằn, cần giữ mực nước ổn định và thăm đồng sát sao để bảo vệ năng suất.";
        } else if (stage.contains("Chín")) {
            return "Lưu ý giai đoạn Chín sữa / Chín sáp: Hạn chế tối đa phun thuốc hóa học để đảm bảo thời gian cách ly an toàn trước thu hoạch.";
        }
        return "Lưu ý giai đoạn Mạ / Đẻ nhánh: Tập trung cân đối phân đạm - kali và giữ mật độ thông thoáng để hạn chế nấm bệnh phát sinh sớm.";
    }

    // ==================== TAB 2: XẾP HẠNG BỆNH ====================
    private void setupRankingTab() {
        List<DiseaseInfo> ranked = knowledgeRepo.getRankedDiseases();
        RankingAdapter adapter = new RankingAdapter(ranked, this::showDiseaseDetailSheet);
        binding.rvRanking.setLayoutManager(new LinearLayoutManager(this));
        binding.rvRanking.setAdapter(adapter);
    }

    private void showDiseaseDetailSheet(DiseaseInfo info) {
        if (info == null) return;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        DialogDiseaseDetailBinding sheetBinding = DialogDiseaseDetailBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheetBinding.getRoot());

        sheetBinding.tvDetailTitle.setText(info.vietnameseName + " (" + info.englishName + ")");
        sheetBinding.tvDetailCause.setText("Tác nhân: " + info.causeType);
        sheetBinding.tvDetailRank.setText(String.format(
                Locale.getDefault(), "%s  |  Nguy hại: %.1f / 5.0", info.spreadRankText, info.severityScore));
        sheetBinding.tvDetailSymptoms.setText(info.symptoms);
        sheetBinding.tvDetailTreatments.setText(formatBulletList(info.recommendedTreatments));
        sheetBinding.tvDetailPrevention.setText(formatBulletList(info.preventionTips));
        sheetBinding.tvDetailDisclaimer.setText(info.disclaimer);

        dialog.show();
    }

    // ==================== TAB 3: CÔNG CỤ (MÁY TÍNH) ====================
    private void setupToolsTab() {
        String[] units = {"Công Nam Bộ (1.000 m²)", "Hecta (10.000 m²)", "Mét vuông (m²)"};
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, units);
        binding.spAreaUnit.setAdapter(unitAdapter);

        binding.btnCalculate.setOnClickListener(v -> {
            String areaStr = binding.etArea.getText().toString().trim();
            String rateStr = binding.etRatePerHa.getText().toString().trim();
            if (areaStr.isEmpty() || rateStr.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ diện tích và định mức", Toast.LENGTH_SHORT).show();
                return;
            }
            double area = Double.parseDouble(areaStr);
            double ratePerHa = Double.parseDouble(rateStr);

            // Quy đổi diện tích về hecta (ha)
            int unitPos = binding.spAreaUnit.getSelectedItemPosition();
            double areaInHa;
            if (unitPos == 0) areaInHa = (area * 1000.0) / 10000.0;      // Công Nam Bộ
            else if (unitPos == 1) areaInHa = area;                      // Hecta
            else areaInHa = area / 10000.0;                              // m²

            double estimatedAmount = areaInHa * ratePerHa;
            binding.tvCalcResult.setText(String.format(
                    Locale.getDefault(),
                    "Diện tích quy đổi: %.3f ha\nLượng phân/dung dịch ước tính: %.2f (kg hoặc lít)\n(Hệ số: 1 ha = 10.000 m² = 10 công)",
                    areaInHa, estimatedAmount
            ));
        });
    }

    // ==================== TAB 4: LỊCH SỬ ====================
    private void setupHistoryTab() {
        List<String> filterOptions = new ArrayList<>();
        filterOptions.add("Tất cả");
        for (DiseaseInfo d : knowledgeRepo.getRankedDiseases()) {
            filterOptions.add(d.vietnameseName);
        }
        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, filterOptions);
        binding.spHistoryFilter.setAdapter(filterAdapter);

        binding.spHistoryFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedHistoryFilter = filterOptions.get(position);
                refreshHistoryList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        historyAdapter = new HistoryAdapter(new ArrayList<>(), new HistoryAdapter.OnHistoryActionListener() {
            @Override
            public void onItemClick(ScanHistoryItem item) {
                showDiseaseDetailSheet(knowledgeRepo.getByLabel(item.label));
            }

            @Override
            public void onDeleteClick(ScanHistoryItem item) {
                historyStorage.deleteById(item.id);
                refreshHistoryList();
            }
        });

        binding.rvHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvHistory.setAdapter(historyAdapter);

        binding.btnClearHistory.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Xóa toàn bộ lịch sử?")
                .setMessage("Hành động này sẽ xóa tất cả các lần kiểm tra đã lưu trên máy.")
                .setPositiveButton("Xóa", (d, w) -> {
                    historyStorage.clearAll();
                    refreshHistoryList();
                })
                .setNegativeButton("Hủy", null)
                .show());
    }

    private void refreshHistoryList() {
        List<ScanHistoryItem> all = historyStorage.getAll();
        List<ScanHistoryItem> filtered = new ArrayList<>();
        for (ScanHistoryItem item : all) {
            if ("Tất cả".equals(selectedHistoryFilter) || selectedHistoryFilter.equals(item.vietnameseName)) {
                filtered.add(item);
            }
        }
        historyAdapter.updateData(filtered);
        binding.tvHistoryEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private String formatBulletList(List<String> items) {
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            sb.append("• ").append(items.get(i));
            if (i < items.size() - 1) sb.append("\n");
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (classifier != null) classifier.close();
        aiExecutor.shutdown();
    }
}