package com.example.photobooth;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FrameSelectionActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    private LinearLayout layoutFrameList;
    private TextView tvNoFrames, tvFrameEventName;
    private ProgressBar progressFrames;
    private Button btnContinueWithFrame;

    private String eventId;
    private String eventName;
    private String photoLayout;

    private FrameItem selectedFrame;

    private final ArrayList<FrameItem> frameList =
            new ArrayList<>();

    private final ExecutorService imageExecutor =
            Executors.newFixedThreadPool(3);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_frame_selection);

        db = FirebaseFirestore.getInstance();

        layoutFrameList = findViewById(R.id.layoutFrameList);
        tvNoFrames = findViewById(R.id.tvNoFrames);
        tvFrameEventName = findViewById(R.id.tvFrameEventName);
        progressFrames = findViewById(R.id.progressFrames);
        btnContinueWithFrame =
                findViewById(R.id.btnContinueWithFrame);

        eventId = getIntent().getStringExtra("eventId");
        eventName = getIntent().getStringExtra("eventName");
        photoLayout = getIntent().getStringExtra("photoLayout");

        if (eventId == null || photoLayout == null) {
            Toast.makeText(
                    this,
                    "Missing event information.",
                    Toast.LENGTH_LONG
            ).show();

            finish();
            return;
        }

        tvFrameEventName.setText(
                "Event: " + (eventName == null ? "" : eventName)
                        + "\nPhoto layout: " + photoLayout + " photos"
        );

        loadFrames();

        btnContinueWithFrame.setOnClickListener(v -> {

            if (selectedFrame == null) {
                Toast.makeText(
                        this,
                        "Please select a photo frame.",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            Intent intent = new Intent(
                    FrameSelectionActivity.this,
                    CameraActivity.class
            );

            intent.putExtra("frameId", selectedFrame.frameId);
            intent.putExtra("frameName", selectedFrame.frameName);
            intent.putExtra("frameUrl", selectedFrame.imageUrl);

            intent.putExtra("eventId", eventId);
            intent.putExtra("eventName", eventName);
            intent.putExtra("photoLayout", photoLayout);

            intent.putExtra(
                    "studentName",
                    getIntent().getStringExtra("studentName")
            );

            Toast.makeText(
                    FrameSelectionActivity.this,
                    "Opening camera...",
                    Toast.LENGTH_SHORT
            ).show();

            startActivity(intent);
        });
    }

    private void loadFrames() {

        progressFrames.setVisibility(View.VISIBLE);
        tvNoFrames.setVisibility(View.GONE);

        db.collection("frames")
                .whereEqualTo("eventId", eventId)
                .whereEqualTo("photoLayout", photoLayout)
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    progressFrames.setVisibility(View.GONE);

                    frameList.clear();
                    layoutFrameList.removeAllViews();

                    for (QueryDocumentSnapshot document :
                            querySnapshot) {

                        String name =
                                document.getString("frameName");

                        String imageUrl =
                                document.getString("imageUrl");

                        if (name != null && imageUrl != null) {

                            frameList.add(new FrameItem(
                                    document.getId(),
                                    name,
                                    imageUrl
                            ));
                        }
                    }

                    if (frameList.isEmpty()) {

                        tvNoFrames.setVisibility(View.VISIBLE);
                        return;
                    }

                    for (FrameItem frame : frameList) {
                        addFrameCard(frame);
                    }
                })
                .addOnFailureListener(e -> {

                    progressFrames.setVisibility(View.GONE);

                    Toast.makeText(
                            this,
                            "Could not load frames: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void addFrameCard(FrameItem frame) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16, 16, 16, 16);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = 20;

        card.setLayoutParams(cardParams);
        card.setBackground(createCardBackground(false));

        ImageView imageView = new ImageView(this);

        LinearLayout.LayoutParams imageParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        320
                );

        imageView.setLayoutParams(imageParams);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setBackgroundColor(Color.WHITE);

        card.addView(imageView);

        TextView nameView = new TextView(this);

        nameView.setText(frame.frameName);
        nameView.setTextColor(Color.rgb(73, 50, 61));
        nameView.setTextSize(16);
        nameView.setTypeface(null, Typeface.BOLD);
        nameView.setPadding(4, 14, 4, 4);

        card.addView(nameView);

        TextView statusView = new TextView(this);

        statusView.setText("Tap to select");
        statusView.setTextColor(Color.DKGRAY);
        statusView.setTextSize(13);
        statusView.setPadding(4, 4, 4, 4);

        card.addView(statusView);

        card.setOnClickListener(v -> {

            selectedFrame = frame;

            for (int i = 0;
                 i < layoutFrameList.getChildCount();
                 i++) {

                View child = layoutFrameList.getChildAt(i);

                child.setBackground(
                        createCardBackground(child == card)
                );
            }

            for (int i = 0;
                 i < layoutFrameList.getChildCount();
                 i++) {

                View child = layoutFrameList.getChildAt(i);

                if (child instanceof LinearLayout) {

                    LinearLayout selectedCard =
                            (LinearLayout) child;

                    TextView status =
                            (TextView) selectedCard.getChildAt(2);

                    if (selectedCard == card) {
                        status.setText("Selected ✓");
                    } else {
                        status.setText("Tap to select");
                    }
                }
            }
        });

        layoutFrameList.addView(card);

        imageExecutor.execute(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(frame.imageUrl);

                connection =
                        (HttpURLConnection) url.openConnection();

                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                Bitmap bitmap;

                try (InputStream input =
                             connection.getInputStream()) {

                    bitmap = BitmapFactory.decodeStream(input);
                }

                if (bitmap != null) {

                    runOnUiThread(() -> {

                        if (!isFinishing() && !isDestroyed()) {
                            imageView.setImageBitmap(bitmap);
                        }
                    });
                }

            } catch (Exception e) {

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private GradientDrawable createCardBackground(
            boolean selected) {

        GradientDrawable background =
                new GradientDrawable();

        background.setColor(Color.WHITE);
        background.setCornerRadius(18);

        if (selected) {

            background.setStroke(
                    5,
                    Color.rgb(217, 79, 131)
            );

        } else {

            background.setStroke(
                    2,
                    Color.LTGRAY
            );
        }

        return background;
    }

    private static class FrameItem {

        String frameId;
        String frameName;
        String imageUrl;

        FrameItem(
                String frameId,
                String frameName,
                String imageUrl) {

            this.frameId = frameId;
            this.frameName = frameName;
            this.imageUrl = imageUrl;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        imageExecutor.shutdown();
    }
}
