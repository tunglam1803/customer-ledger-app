package com.example.customer_ledger_app.fragment;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.pm.PackageManager;
import android.media.Image;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.customer_ledger_app.R;
import com.google.android.material.card.MaterialCardView;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.net.Uri;

public class BarcodeScannerFragment extends Fragment {

    public interface OnScanResultListener {
        void onScanResult(String rawValue, int barcodeFormat);
    }

    private static final int CAMERA_PERMISSION_CODE = 1001;

    private PreviewView cameraPreview;
    private ImageButton btnClose, btnFlash;
    private MaterialCardView cardScanResult;
    private TextView tvResultValue;
    private View laserLine;
    private ExecutorService cameraExecutor;
    private Camera camera;
    private boolean flashOn = false;
    private boolean scanPaused = false;
    private OnScanResultListener listener;
    private String lastResult = null;
    private ObjectAnimator laserAnimator;
    private ActivityResultLauncher<String> pickImageLauncher;
    private BarcodeScanner scanner;

    public static BarcodeScannerFragment newInstance(OnScanResultListener listener) {
        BarcodeScannerFragment f = new BarcodeScannerFragment();
        f.listener = listener;
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickImageLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) {
                processImageFromUri(uri);
            }
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_barcode_scanner, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        cameraPreview = view.findViewById(R.id.cameraPreview);
        btnClose = view.findViewById(R.id.btnScanClose);
        btnFlash = view.findViewById(R.id.btnFlashToggle);
        ImageButton btnGallery = view.findViewById(R.id.btnPickGallery);
        cardScanResult = view.findViewById(R.id.cardScanResult);
        tvResultValue = view.findViewById(R.id.tvResultValue);
        laserLine = view.findViewById(R.id.laserLine);

        cameraExecutor = Executors.newSingleThreadExecutor();

        btnClose.setOnClickListener(v -> requireActivity().onBackPressed());

        btnFlash.setOnClickListener(v -> {
            flashOn = !flashOn;
            if (camera != null) {
                camera.getCameraControl().enableTorch(flashOn);
            }
            btnFlash.setImageResource(flashOn ? R.drawable.ic_flash_on : R.drawable.ic_flash_off);
        });

        btnGallery.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        view.findViewById(R.id.btnScanAgain).setOnClickListener(v -> resumeScanning());

        view.findViewById(R.id.btnScanUseResult).setOnClickListener(v -> {
            if (listener != null && lastResult != null) {
                requireActivity().onBackPressed();
            }
        });

        startLaserAnimation();

        if (hasCameraPermission()) {
            startCamera();
        } else {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(requireContext(), getString(R.string.camera_permission_denied), Toast.LENGTH_LONG).show();
                requireActivity().onBackPressed();
            }
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = future.get();
                bindCamera(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(requireContext(), getString(R.string.camera_error), Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void bindCamera(ProcessCameraProvider cameraProvider) {
        cameraProvider.unbindAll();

        CameraSelector selector = CameraSelector.DEFAULT_BACK_CAMERA;

        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(cameraPreview.getSurfaceProvider());

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                        Barcode.FORMAT_QR_CODE,
                        Barcode.FORMAT_EAN_13,
                        Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_CODE_128,
                        Barcode.FORMAT_CODE_39,
                        Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E,
                        Barcode.FORMAT_DATA_MATRIX
                )
                .build();

        scanner = BarcodeScanning.getClient(options);

        imageAnalysis.setAnalyzer(cameraExecutor, imageProxy -> {
            if (scanPaused) {
                imageProxy.close();
                return;
            }

            Image mediaImage = imageProxy.getImage();
            if (mediaImage != null) {
                InputImage image = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.getImageInfo().getRotationDegrees()
                );

                scanner.process(image)
                        .addOnSuccessListener(barcodes -> {
                            for (Barcode barcode : barcodes) {
                                String raw = barcode.getRawValue();
                                if (raw != null && !raw.isEmpty()) {
                                    scanPaused = true;
                                    lastResult = raw;
                                    if (listener != null) listener.onScanResult(raw, barcode.getFormat());
                                    requireActivity().runOnUiThread(() -> showResult(raw));
                                    break;
                                }
                            }
                        })
                        .addOnCompleteListener(task -> imageProxy.close());
            } else {
                imageProxy.close();
            }
        });

        camera = cameraProvider.bindToLifecycle(getViewLifecycleOwner(), selector, preview, imageAnalysis);
    }

    private void showResult(String value) {
        tvResultValue.setText(value);
        cardScanResult.setVisibility(View.VISIBLE);
        stopLaserAnimation();
    }

    private void processImageFromUri(Uri uri) {
        try {
            InputImage image = InputImage.fromFilePath(requireContext(), uri);
            if (scanner == null) {
                BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                        .build();
                scanner = BarcodeScanning.getClient(options);
            }
            
            scanner.process(image)
                    .addOnSuccessListener(barcodes -> {
                        if (barcodes.isEmpty()) {
                            Toast.makeText(requireContext(), R.string.no_barcode_found, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        for (Barcode barcode : barcodes) {
                            String raw = barcode.getRawValue();
                            if (raw != null && !raw.isEmpty()) {
                                scanPaused = true;
                                lastResult = raw;
                                if (listener != null) listener.onScanResult(raw, barcode.getFormat());
                                showResult(raw);
                                break;
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(requireContext(), "Lỗi xử lý ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } catch (IOException e) {
            Toast.makeText(requireContext(), "Lỗi đọc file ảnh", Toast.LENGTH_SHORT).show();
        }
    }

    private void resumeScanning() {
        cardScanResult.setVisibility(View.GONE);
        lastResult = null;
        scanPaused = false;
        startLaserAnimation();
    }

    private void startLaserAnimation() {
        if (laserLine == null || laserAnimator != null && laserAnimator.isRunning()) return;
        
        // Cần đợi View được layout xong để lấy chiều cao chính xác
        laserLine.post(() -> {
            ViewGroup scannerBox = (ViewGroup) laserLine.getParent();
            float height = scannerBox.getHeight();
            
            laserAnimator = ObjectAnimator.ofFloat(laserLine, "translationY", 0f, height);
            laserAnimator.setDuration(2000);
            laserAnimator.setRepeatCount(ValueAnimator.INFINITE);
            laserAnimator.setRepeatMode(ValueAnimator.REVERSE);
            laserAnimator.start();
        });
    }

    private void stopLaserAnimation() {
        if (laserAnimator != null) laserAnimator.cancel();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        stopLaserAnimation();
        if (cameraExecutor != null) cameraExecutor.shutdown();
    }
}
