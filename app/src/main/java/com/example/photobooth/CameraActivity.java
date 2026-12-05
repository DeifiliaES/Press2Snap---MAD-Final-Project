
package com.example.photobooth;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraActivity extends AppCompatActivity {

    private FrameLayout canvasArea;
    private FrameLayout photoCanvas;
    private FrameLayout photoGrid;
    private ImageView ivCameraFrame;
    private Button btnCapturePhoto;
    private Button btnSavePhotos;
    private TextView tvPhotoCounter;
    private TextView tvCountdown;

    private PreviewView cameraPreview;

    private ProcessCameraProvider cameraProvider;
    private ImageCapture imageCapture;

    private ExecutorService cameraExecutor;
    private Handler handler;

    private final ArrayList<String> capturedPhotoPaths = new ArrayList<>();
    private final ArrayList<FrameLayout> photoSlots = new ArrayList<>();

    private ActivityResultLauncher<String> requestCameraPermission;

    private String frameUrl;
    private String frameName;
    private String photoLayout;

    private int photoCount = 4;
    private int currentPhoto = 0;

    private boolean cameraReady = false;
    private boolean frameLoaded = false;
    private boolean sessionRunning = false;
    private boolean sessionCompleted = false;
    private boolean savingPhotos = false;

    private int countdownValue = 3;

    private static final int DESIGN_WIDTH = 1080;
    private static final int DESIGN_HEIGHT = 1920;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);

        canvasArea = findViewById(R.id.canvasArea);
        photoCanvas = findViewById(R.id.photoCanvas);
        photoGrid = findViewById(R.id.photoGrid);
        ivCameraFrame = findViewById(R.id.ivCameraFrame);
        btnCapturePhoto = findViewById(R.id.btnCapturePhoto);
        btnSavePhotos = findViewById(R.id.btnSavePhotos);
        tvPhotoCounter = findViewById(R.id.tvPhotoCounter);
        tvCountdown = findViewById(R.id.tvCountdown);

        cameraExecutor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        frameUrl = getIntent().getStringExtra("frameUrl");
        frameName = getIntent().getStringExtra("frameName");
        photoLayout = getIntent().getStringExtra("photoLayout");

        photoCount = parsePhotoCount(photoLayout);

        btnSavePhotos.setVisibility(View.GONE);
        tvCountdown.setVisibility(View.GONE);

        cameraPreview = new PreviewView(this);
        cameraPreview.setImplementationMode(
                PreviewView.ImplementationMode.COMPATIBLE
        );
        cameraPreview.setScaleType(
                PreviewView.ScaleType.FILL_CENTER
        );

        canvasArea.post(this::setupFixedCanvas);

        tvPhotoCounter.setText(
                "Ready to capture " + photoCount + " photos"
        );

        requestCameraPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        startCamera();
                    } else {
                        Toast.makeText(
                                this,
                                "Camera permission is required",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );

        btnCapturePhoto.setOnClickListener(v -> {
            if (sessionCompleted) {
                resetPhotoSession();
                return;
            }

            if (!cameraReady) {
                Toast.makeText(
                        this,
                        "Camera is not ready yet",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            if (!frameLoaded) {
                Toast.makeText(
                        this,
                        "Please wait for the photo frame to load",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            startPhotoSession();
        });

        btnSavePhotos.setOnClickListener(v -> savePhotosToGallery());

        loadFrameImage();
        checkCameraPermission();
    }

    private int parsePhotoCount(String layout) {
        if (layout == null) {
            return 4;
        }

        String numbers = layout.replaceAll("[^0-9]", "");

        if (numbers.isEmpty()) {
            return 4;
        }

        try {
            int count = Integer.parseInt(numbers);

            if (count == 2 || count == 4 || count == 6) {
                return count;
            }
        } catch (NumberFormatException ignored) {
        }

        return 4;
    }

    private void setupFixedCanvas() {
        int availableWidth = canvasArea.getWidth();
        int availableHeight = canvasArea.getHeight();

        if (availableWidth <= 0 || availableHeight <= 0) {
            return;
        }

        float scale = Math.min(
                availableWidth / (float) DESIGN_WIDTH,
                availableHeight / (float) DESIGN_HEIGHT
        );

        int canvasWidth = Math.round(DESIGN_WIDTH * scale);
        int canvasHeight = Math.round(DESIGN_HEIGHT * scale);

        FrameLayout.LayoutParams canvasParams =
                new FrameLayout.LayoutParams(
                        canvasWidth,
                        canvasHeight,
                        Gravity.CENTER
                );

        photoCanvas.setLayoutParams(canvasParams);

        photoCanvas.post(() -> {
            createPhotoSlots();
            showCameraInSlot(0);
        });
    }

    private void createPhotoSlots() {
        photoGrid.removeAllViews();
        photoSlots.clear();

        float scale = photoCanvas.getWidth() / (float) DESIGN_WIDTH;

        for (int i = 0; i < photoCount; i++) {
            FrameLayout slot = new FrameLayout(this);
            slot.setBackgroundColor(Color.BLACK);

            int x;
            int y;
            int width;
            int height;

            if (photoCount == 6) {
                width = 306;
                height = 443;

                int column = i % 2;
                int row = i / 2;

                x = column == 0 ? 65 : 710;
                y = 45 + (row * 464);

            } else {
                width = 486;
                height = 710;

                int column = i % 2;
                int row = i / 2;

                x = column == 0 ? 60 : 534;
                y = row == 0 ? 73 : 786;
            }

            FrameLayout.LayoutParams slotParams =
                    new FrameLayout.LayoutParams(
                            Math.round(width * scale),
                            Math.round(height * scale)
                    );

            slotParams.leftMargin = Math.round(x * scale);
            slotParams.topMargin = Math.round(y * scale);

            photoGrid.addView(slot, slotParams);
            photoSlots.add(slot);
        }
    }

    private void showCameraInSlot(int index) {
        if (index < 0 || index >= photoSlots.size()) {
            return;
        }

        if (cameraPreview.getParent() != null) {
            ((ViewGroup) cameraPreview.getParent())
                    .removeView(cameraPreview);
        }

        FrameLayout slot = photoSlots.get(index);
        slot.removeAllViews();

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );

        slot.addView(cameraPreview, params);
    }

    private void showCapturedPhoto(int index, Bitmap bitmap) {
        if (index < 0 || index >= photoSlots.size()) {
            return;
        }

        FrameLayout slot = photoSlots.get(index);
        slot.removeAllViews();

        ImageView imageView = new ImageView(this);
        imageView.setImageBitmap(bitmap);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setBackgroundColor(Color.BLACK);

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );

        slot.addView(imageView, params);
    }

    private void checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            requestCameraPermission.launch(
                    Manifest.permission.CAMERA
            );
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                initializeCamera();
            } catch (Exception e) {
                Toast.makeText(
                        this,
                        "Unable to start camera: " + e.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void initializeCamera() {
        if (cameraProvider == null) {
            return;
        }

        Preview preview = new Preview.Builder().build();

        preview.setSurfaceProvider(
                cameraPreview.getSurfaceProvider()
        );

        imageCapture = new ImageCapture.Builder()
                .setCaptureMode(
                        ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                )
                .setTargetRotation(
                        getWindowManager()
                                .getDefaultDisplay()
                                .getRotation()
                )
                .build();

        CameraSelector cameraSelector =
                CameraSelector.DEFAULT_BACK_CAMERA;

        try {
            cameraProvider.unbindAll();

            cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageCapture
            );

            cameraReady = true;
            updateStartButton();

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Camera initialization failed",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void loadFrameImage() {
        if (frameUrl == null || frameUrl.trim().isEmpty()) {
            frameLoaded = true;
            updateStartButton();
            return;
        }

        new Thread(() -> {
            Bitmap bitmap = null;
            HttpURLConnection connection = null;

            try {
                URL url = new URL(frameUrl);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setDoInput(true);
                connection.connect();

                try (InputStream inputStream = connection.getInputStream()) {
                    bitmap = BitmapFactory.decodeStream(inputStream);
                }

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            Bitmap finalBitmap = bitmap;

            runOnUiThread(() -> {
                if (finalBitmap != null) {
                    ivCameraFrame.setScaleType(ImageView.ScaleType.FIT_XY);
                    ivCameraFrame.setImageBitmap(finalBitmap);
                    ivCameraFrame.setVisibility(View.VISIBLE);
                    frameLoaded = true;
                    updateStartButton();
                } else {
                    frameLoaded = false;

                    Toast.makeText(
                            this,
                            "Unable to load photo frame",
                            Toast.LENGTH_LONG
                    ).show();
                }
            });

        }).start();
    }

    private void updateStartButton() {
        if (cameraReady && frameLoaded) {
            btnCapturePhoto.setEnabled(true);
            btnCapturePhoto.setText("Start Photo Session");
        } else {
            btnCapturePhoto.setEnabled(false);
            btnCapturePhoto.setText("Loading...");
        }
    }

    private void startPhotoSession() {
        if (sessionRunning || currentPhoto >= photoCount) {
            return;
        }

        sessionRunning = true;
        countdownValue = 3;

        btnCapturePhoto.setEnabled(false);
        btnSavePhotos.setVisibility(View.GONE);

        runCountdown();
    }

    private void runCountdown() {
        if (!sessionRunning) {
            return;
        }

        if (countdownValue > 0) {
            tvCountdown.setText(
                    String.valueOf(countdownValue)
            );

            tvCountdown.setVisibility(View.VISIBLE);

            countdownValue--;

            handler.postDelayed(this::runCountdown, 1000);

        } else {
            tvCountdown.setText("Smile!");

            handler.postDelayed(() -> {
                tvCountdown.setVisibility(View.GONE);
                captureCurrentPhoto();
            }, 700);
        }
    }

    private void captureCurrentPhoto() {
        if (imageCapture == null || currentPhoto >= photoCount) {
            finishPhotoSessionWithError(
                    "Unable to capture photo"
            );
            return;
        }

        File directory = new File(
                getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                "SnapDayPhotos"
        );

        if (!directory.exists() && !directory.mkdirs()) {
            finishPhotoSessionWithError(
                    "Unable to create photo folder"
            );
            return;
        }

        String fileName = "SnapDay_"
                + System.currentTimeMillis() + ".jpg";

        File photoFile = new File(directory, fileName);

        ImageCapture.OutputFileOptions outputOptions =
                new ImageCapture.OutputFileOptions.Builder(photoFile)
                        .build();

        imageCapture.takePicture(
                outputOptions,
                cameraExecutor,
                new ImageCapture.OnImageSavedCallback() {

                    @Override
                    public void onImageSaved(
                            ImageCapture.OutputFileResults outputFileResults
                    ) {
                        try {
                            Bitmap bitmap = BitmapFactory.decodeFile(
                                    photoFile.getAbsolutePath()
                            );

                            if (bitmap == null) {
                                throw new Exception(
                                        "Unable to read captured photo"
                                );
                            }

                            bitmap = rotateBitmapIfRequired(
                                    photoFile,
                                    bitmap
                            );

                            Bitmap finalBitmap = bitmap;
                            int photoIndex = currentPhoto;

                            runOnUiThread(() -> {
                                capturedPhotoPaths.add(
                                        photoFile.getAbsolutePath()
                                );

                                showCapturedPhoto(
                                        photoIndex,
                                        finalBitmap
                                );

                                currentPhoto++;

                                tvPhotoCounter.setText(
                                        "Photo " + currentPhoto
                                                + " of " + photoCount
                                                + " captured"
                                );

                                if (currentPhoto < photoCount) {
                                    showCameraInSlot(currentPhoto);

                                    countdownValue = 3;
                                    runCountdown();

                                } else {
                                    completePhotoSession();
                                }
                            });

                        } catch (Exception e) {
                            runOnUiThread(() ->
                                    finishPhotoSessionWithError(
                                            "Unable to process captured photo"
                                    )
                            );
                        }
                    }

                    @Override
                    public void onError(
                            ImageCaptureException exception
                    ) {
                        runOnUiThread(() ->
                                finishPhotoSessionWithError(
                                        "Photo capture failed"
                                )
                        );
                    }
                }
        );
    }

    private Bitmap rotateBitmapIfRequired(
            File file,
            Bitmap bitmap
    ) {
        try {
            ExifInterface exif =
                    new ExifInterface(file.getAbsolutePath());

            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
            );

            Matrix matrix = new Matrix();

            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;

                case ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;

                case ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;

                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                    matrix.postScale(-1, 1);
                    break;

                case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                    matrix.postScale(1, -1);
                    break;

                case ExifInterface.ORIENTATION_TRANSPOSE:
                    matrix.postRotate(90);
                    matrix.postScale(-1, 1);
                    break;

                case ExifInterface.ORIENTATION_TRANSVERSE:
                    matrix.postRotate(270);
                    matrix.postScale(-1, 1);
                    break;

                default:
                    return bitmap;
            }

            Bitmap rotatedBitmap = Bitmap.createBitmap(
                    bitmap,
                    0,
                    0,
                    bitmap.getWidth(),
                    bitmap.getHeight(),
                    matrix,
                    true
            );

            if (rotatedBitmap != bitmap) {
                bitmap.recycle();
            }

            return rotatedBitmap;

        } catch (Exception e) {
            return bitmap;
        }
    }

    private void completePhotoSession() {
        sessionRunning = false;
        sessionCompleted = true;

        tvCountdown.setVisibility(View.GONE);

        tvPhotoCounter.setText(
                "All " + photoCount + " photos captured!"
        );

        btnCapturePhoto.setText("Retake Photo");
        btnCapturePhoto.setEnabled(true);

        btnSavePhotos.setVisibility(View.VISIBLE);
        btnSavePhotos.setEnabled(true);
    }

    private void resetPhotoSession() {
        handler.removeCallbacksAndMessages(null);

        capturedPhotoPaths.clear();

        currentPhoto = 0;
        countdownValue = 3;

        sessionRunning = false;
        sessionCompleted = false;
        savingPhotos = false;

        tvCountdown.setVisibility(View.GONE);

        createPhotoSlots();
        showCameraInSlot(0);

        tvPhotoCounter.setText(
                "Ready to capture " + photoCount + " photos"
        );

        btnCapturePhoto.setText("Start Photo Session");
        btnCapturePhoto.setEnabled(cameraReady && frameLoaded);

        btnSavePhotos.setVisibility(View.GONE);
    }

    private void savePhotosToGallery() {
        if (savingPhotos) {
            return;
        }

        if (!sessionCompleted
                || capturedPhotoPaths.size() != photoCount) {
            Toast.makeText(
                    this,
                    "Please capture all photos first",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (photoCanvas.getWidth() <= 0
                || photoCanvas.getHeight() <= 0) {
            Toast.makeText(
                    this,
                    "Unable to create combined photo",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        savingPhotos = true;
        btnSavePhotos.setEnabled(false);
        btnSavePhotos.setText("Saving...");

        Bitmap combinedBitmap;

        try {
            int outputWidth = DESIGN_WIDTH;
            int outputHeight = DESIGN_HEIGHT;

            combinedBitmap = Bitmap.createBitmap(
                    outputWidth,
                    outputHeight,
                    Bitmap.Config.ARGB_8888
            );

            Canvas canvas = new Canvas(combinedBitmap);
            canvas.drawColor(Color.TRANSPARENT);

            float scale = Math.min(
                    outputWidth / (float) photoCanvas.getWidth(),
                    outputHeight / (float) photoCanvas.getHeight()
            );

            float drawnWidth = photoCanvas.getWidth() * scale;
            float drawnHeight = photoCanvas.getHeight() * scale;

            float offsetX = (outputWidth - drawnWidth) / 2f;
            float offsetY = (outputHeight - drawnHeight) / 2f;

            canvas.save();
            canvas.translate(offsetX, offsetY);
            canvas.scale(scale, scale);

            photoCanvas.draw(canvas);

            canvas.restore();

        } catch (Exception e) {
            savingPhotos = false;
            btnSavePhotos.setEnabled(true);
            btnSavePhotos.setText("Save Photos");

            Toast.makeText(
                    this,
                    "Unable to combine photos",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        cameraExecutor.execute(() -> {
            Uri savedUri = null;
            boolean success = false;

            try {
                String fileName = "SnapDay_Combined_"
                        + new SimpleDateFormat(
                        "yyyyMMdd_HHmmss",
                        Locale.getDefault()
                ).format(new Date())
                        + ".png";

                ContentValues values = new ContentValues();

                values.put(
                        MediaStore.Images.Media.DISPLAY_NAME,
                        fileName
                );

                values.put(
                        MediaStore.Images.Media.MIME_TYPE,
                        "image/png"
                );

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/SnapDay"
                    );

                    values.put(
                            MediaStore.Images.Media.IS_PENDING,
                            1
                    );
                } else {
                    File picturesDirectory =
                            Environment.getExternalStoragePublicDirectory(
                                    Environment.DIRECTORY_PICTURES
                            );

                    File snapDayDirectory = new File(
                            picturesDirectory,
                            "SnapDay"
                    );

                    if (!snapDayDirectory.exists()) {
                        snapDayDirectory.mkdirs();
                    }

                    File outputFile = new File(
                            snapDayDirectory,
                            fileName
                    );

                    values.put(
                            MediaStore.Images.Media.DATA,
                            outputFile.getAbsolutePath()
                    );
                }

                savedUri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                );

                if (savedUri == null) {
                    throw new Exception(
                            "Unable to create gallery file"
                    );
                }

                try (OutputStream outputStream =
                             getContentResolver().openOutputStream(savedUri)) {

                    if (outputStream == null) {
                        throw new Exception(
                                "Unable to open gallery file"
                        );
                    }

                    boolean compressed = combinedBitmap.compress(
                            Bitmap.CompressFormat.PNG,
                            100,
                            outputStream
                    );

                    if (!compressed) {
                        throw new Exception(
                                "Unable to encode combined photo"
                        );
                    }

                    outputStream.flush();
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues completedValues =
                            new ContentValues();

                    completedValues.put(
                            MediaStore.Images.Media.IS_PENDING,
                            0
                    );

                    getContentResolver().update(
                            savedUri,
                            completedValues,
                            null,
                            null
                    );
                }

                success = true;

            } catch (Exception e) {
                e.printStackTrace();

                if (savedUri != null) {
                    getContentResolver().delete(
                            savedUri,
                            null,
                            null
                    );
                }

            } finally {
                combinedBitmap.recycle();
            }

            boolean finalSuccess = success;

            runOnUiThread(() -> {
                savingPhotos = false;

                btnSavePhotos.setEnabled(true);
                btnSavePhotos.setText("Save Photos");

                if (finalSuccess) {
                    Toast.makeText(
                            this,
                            "Photos saved! Enjoy!",
                            Toast.LENGTH_LONG
                    ).show();
                } else {
                    Toast.makeText(
                            this,
                            "Failed to save combined photo",
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        });
    }

    private void finishPhotoSessionWithError(String message) {
        sessionRunning = false;

        handler.removeCallbacksAndMessages(null);

        tvCountdown.setVisibility(View.GONE);

        btnCapturePhoto.setEnabled(true);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }

        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }

        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}
