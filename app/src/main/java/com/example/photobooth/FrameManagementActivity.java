
package com.example.photobooth;

import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FrameManagementActivity extends AppCompatActivity {

    private static final String CLOUD_NAME = "lwgwa0lu";
    private static final String UPLOAD_PRESET = "Press2Snap_Frames";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private Spinner spFrameEvent;
    private EditText etFrameName;
    private RadioGroup rgFrameLayout;
    private Button btnChooseFrame;
    private Button btnUploadFrame;
    private TextView tvSelectedFrame;
    private ProgressBar progressFrameUpload;
    private ActivityResultLauncher<String> imagePicker;
    private Uri selectedImageUri;
    private final ArrayList<String> eventIds = new ArrayList<>();
    private final ArrayList<String> eventNames = new ArrayList<>();

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_frame_management);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        spFrameEvent = findViewById(R.id.spFrameEvent);
        etFrameName = findViewById(R.id.etFrameName);
        rgFrameLayout = findViewById(R.id.rgFrameLayout);
        btnChooseFrame = findViewById(R.id.btnChooseFrame);
        btnUploadFrame = findViewById(R.id.btnUploadFrame);
        tvSelectedFrame = findViewById(R.id.tvSelectedFrame);
        progressFrameUpload = findViewById(R.id.progressFrameUpload);

        progressFrameUpload.setVisibility(View.GONE);

        imagePicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        checkSelectedImage(uri);
                    }
                }
        );

        loadOrganizerEvents();

        btnChooseFrame.setOnClickListener(v -> {
            imagePicker.launch("image/png");
        });

        btnUploadFrame.setOnClickListener(v -> {
            uploadFrame();
        });
    }

    private void loadOrganizerEvents() {

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            finish();
            return;
        }

        String organizerUid = auth.getCurrentUser().getUid();

        db.collection("events")
                .whereEqualTo("organizerUid", organizerUid)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    eventIds.clear();
                    eventNames.clear();

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        String eventId = document.getId();

                        String eventName =
                                document.getString("eventName");

                        if (eventName == null) {
                            eventName = "Unnamed Event";
                        }

                        eventIds.add(eventId);
                        eventNames.add(eventName);
                    }

                    ArrayAdapter<String> adapter =
                            new ArrayAdapter<>(
                                    this,
                                    android.R.layout.simple_spinner_item,
                                    eventNames
                            );

                    adapter.setDropDownViewResource(
                            android.R.layout.simple_spinner_dropdown_item
                    );

                    spFrameEvent.setAdapter(adapter);

                    if (eventNames.isEmpty()) {
                        Toast.makeText(
                                this,
                                "You have not created any events yet.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(
                            this,
                            "Failed to load events: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void checkSelectedImage(Uri uri) {

        try {
            String mimeType = getContentResolver().getType(uri);

            if (mimeType != null &&
                    !mimeType.equalsIgnoreCase("image/png")) {

                Toast.makeText(
                        this,
                        "Please select a PNG image only.",
                        Toast.LENGTH_LONG
                ).show();

                selectedImageUri = null;
                tvSelectedFrame.setText("No image selected");
                return;
            }

            selectedImageUri = uri;

            String fileName = getFileName(uri);

            tvSelectedFrame.setText(
                    "Selected: " + fileName
            );

        } catch (Exception e) {

            selectedImageUri = null;

            Toast.makeText(
                    this,
                    "Unable to select image: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void uploadFrame() {

        int eventPosition = spFrameEvent.getSelectedItemPosition();

        if (eventPosition < 0 || eventPosition >= eventIds.size()) {
            Toast.makeText(
                    this,
                    "Please select an event.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String frameName =
                etFrameName.getText().toString().trim();

        if (frameName.isEmpty()) {
            etFrameName.setError("Enter a frame name");
            return;
        }

        if (selectedImageUri == null) {
            Toast.makeText(
                    this,
                    "Please choose a PNG frame.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        int selectedRadioId = rgFrameLayout.getCheckedRadioButtonId();

        if (selectedRadioId == -1) {
            Toast.makeText(
                    this,
                    "Please select a photo layout.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String photoLayout;

        if (selectedRadioId == R.id.rbFrame2) {
            photoLayout = "2";
        } else if (selectedRadioId == R.id.rbFrame4) {
            photoLayout = "4";
        } else if (selectedRadioId == R.id.rbFrame6) {
            photoLayout = "6";
        } else {
            Toast.makeText(
                    this,
                    "Invalid photo layout.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (auth.getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please log in again.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String eventId = eventIds.get(eventPosition);
        String organizerUid = auth.getCurrentUser().getUid();

        Uri imageUri = selectedImageUri;

        btnUploadFrame.setEnabled(false);
        progressFrameUpload.setVisibility(View.VISIBLE);

        Toast.makeText(
                this,
                "Uploading frame...",
                Toast.LENGTH_SHORT
        ).show();

        executor.execute(() -> {

            try {

                String imageUrl =
                        uploadToCloudinary(imageUri);

                Map<String, Object> frame = new HashMap<>();

                frame.put("eventId", eventId);
                frame.put("frameName", frameName);
                frame.put("imageUrl", imageUrl);
                frame.put("photoLayout", photoLayout);
                frame.put("isActive", true);
                frame.put("organizerUid", organizerUid);
                frame.put("createdAt", FieldValue.serverTimestamp());

                db.collection("frames")
                        .add(frame)
                        .addOnSuccessListener(documentReference -> {

                            progressFrameUpload.setVisibility(View.GONE);
                            btnUploadFrame.setEnabled(true);

                            selectedImageUri = null;

                            etFrameName.setText("");

                            tvSelectedFrame.setText(
                                    "No image selected"
                            );

                            Toast.makeText(
                                    FrameManagementActivity.this,
                                    "Frame uploaded successfully!",
                                    Toast.LENGTH_LONG
                            ).show();
                        })
                        .addOnFailureListener(e -> {

                            progressFrameUpload.setVisibility(View.GONE);
                            btnUploadFrame.setEnabled(true);

                            Toast.makeText(
                                    FrameManagementActivity.this,
                                    "Image uploaded, but Firestore failed: "
                                            + e.getMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        });

            } catch (Exception e) {

                runOnUiThread(() -> {

                    progressFrameUpload.setVisibility(View.GONE);
                    btnUploadFrame.setEnabled(true);

                    Toast.makeText(
                            FrameManagementActivity.this,
                            "Upload failed: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        });
    }

    private String uploadToCloudinary(Uri imageUri)
            throws Exception {

        String boundary = "Boundary-" + UUID.randomUUID();

        byte[] imageBytes;

        try (
                InputStream input =
                        getContentResolver().openInputStream(imageUri);

                ByteArrayOutputStream buffer =
                        new ByteArrayOutputStream()
        ) {

            if (input == null) {
                throw new Exception(
                        "Cannot open selected image."
                );
            }

            byte[] data = new byte[8192];
            int count;

            while ((count = input.read(data)) != -1) {
                buffer.write(data, 0, count);
            }

            imageBytes = buffer.toByteArray();
        }

        byte[] pngSignature = {
                (byte) 0x89,
                0x50,
                0x4E,
                0x47,
                0x0D,
                0x0A,
                0x1A,
                0x0A
        };

        if (imageBytes.length < 8) {
            throw new Exception(
                    "Image file is too small."
            );
        }

        for (int i = 0; i < 8; i++) {

            if (imageBytes[i] != pngSignature[i]) {

                throw new Exception(
                        "This file is not a genuine PNG image."
                );
            }
        }

        android.util.Log.d(
                "SNAPDAY_UPLOAD",
                "Original PNG size: " + imageBytes.length + " bytes"
        );

        URL url = new URL(
                "https://api.cloudinary.com/v1_1/"
                        + CLOUD_NAME
                        + "/image/upload"
        );

        HttpURLConnection connection =
                (HttpURLConnection) url.openConnection();

        try {

            connection.setRequestMethod("POST");
            connection.setDoOutput(true);

            connection.setConnectTimeout(30000);
            connection.setReadTimeout(30000);

            connection.setRequestProperty(
                    "Content-Type",
                    "multipart/form-data; boundary=" + boundary
            );

            try (
                    DataOutputStream output =
                            new DataOutputStream(
                                    connection.getOutputStream()
                            )
            ) {

                writeField(
                        output,
                        boundary,
                        "upload_preset",
                        UPLOAD_PRESET
                );

                output.writeBytes("--" + boundary + "\r\n");

                String fileName = getFileName(imageUri);

                fileName = fileName.replace("\"", "_");

                output.writeBytes(
                        "Content-Disposition: form-data; "
                                + "name=\"file\"; "
                                + "filename=\"" + fileName + "\"\r\n"
                );

                output.writeBytes(
                        "Content-Type: image/png\r\n\r\n"
                );

                output.write(imageBytes);

                output.writeBytes("\r\n");
                output.writeBytes("--" + boundary + "--\r\n");

                output.flush();
            }

            int responseCode = connection.getResponseCode();

            InputStream responseStream;

            if (responseCode >= 200 && responseCode < 300) {
                responseStream = connection.getInputStream();
            } else {
                responseStream = connection.getErrorStream();
            }

            StringBuilder response = new StringBuilder();

            if (responseStream != null) {

                try (
                        BufferedReader reader =
                                new BufferedReader(
                                        new InputStreamReader(responseStream)
                                )
                ) {

                    String line;

                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            if (responseCode < 200 || responseCode >= 300) {

                throw new Exception(
                        "Cloudinary error "
                                + responseCode
                                + ": "
                                + response
                );
            }

            JSONObject json =
                    new JSONObject(response.toString());

            String uploadedFormat =
                    json.optString("format");

            String secureUrl =
                    json.optString("secure_url");

            android.util.Log.d(
                    "SNAPDAY_UPLOAD",
                    "Cloudinary format: " + uploadedFormat
            );

            android.util.Log.d(
                    "SNAPDAY_UPLOAD",
                    "Cloudinary URL: " + secureUrl
            );

            android.util.Log.d(
                    "SNAPDAY_UPLOAD",
                    "Cloudinary response: " + response
            );

            if (!"png".equalsIgnoreCase(uploadedFormat)) {

                throw new Exception(
                        "Cloudinary received the image as "
                                + uploadedFormat
                                + " instead of PNG."
                );
            }

            if (secureUrl.isEmpty()) {

                throw new Exception(
                        "Cloudinary did not return an image URL."
                );
            }

            return secureUrl;

        } finally {
            connection.disconnect();
        }
    }

    private void writeField(
            DataOutputStream output,
            String boundary,
            String fieldName,
            String value
    ) throws Exception {

        output.writeBytes("--" + boundary + "\r\n");

        output.writeBytes(
                "Content-Disposition: form-data; name=\""
                        + fieldName
                        + "\"\r\n\r\n"
        );

        output.writeBytes(value + "\r\n");
    }

    private String getFileName(Uri uri) {

        String result = "frame.png";

        if ("content".equals(uri.getScheme())) {

            try (
                    Cursor cursor = getContentResolver().query(
                            uri,
                            null,
                            null,
                            null,
                            null
                    )
            ) {

                if (cursor != null &&
                        cursor.moveToFirst()) {

                    int nameIndex = cursor.getColumnIndex(
                            OpenableColumns.DISPLAY_NAME
                    );

                    if (nameIndex >= 0) {
                        result = cursor.getString(nameIndex);
                    }
                }

            } catch (Exception e) {
                android.util.Log.e(
                        "SNAPDAY_UPLOAD",
                        "Could not get file name",
                        e
                );
            }
        }

        return result;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
