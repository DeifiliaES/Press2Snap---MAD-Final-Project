package com.example.photobooth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class OrganizerDashboardActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private TextView tvOrganizerEmail;
    private Button btnManageEvents;
    private Button btnManageFrames;
    private Button btnOrganizerLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_organizer_dashboard);

        auth = FirebaseAuth.getInstance();

        tvOrganizerEmail = findViewById(R.id.tvOrganizerEmail);
        btnManageEvents = findViewById(R.id.btnManageEvents);
        btnManageFrames = findViewById(R.id.btnManageFrames);
        btnOrganizerLogout = findViewById(R.id.btnOrganizerLogout);

        if (auth.getCurrentUser() == null) {
            returnToLogin();
            return;
        }

        tvOrganizerEmail.setText(
                "Welcome, " + auth.getCurrentUser().getEmail()
        );

        btnManageEvents.setOnClickListener(v -> {

            Intent intent = new Intent(
                    OrganizerDashboardActivity.this,
                    EventManagementActivity.class
            );

            startActivity(intent);

        });

        btnManageFrames.setOnClickListener(v -> {
            Intent intent = new Intent(
                    OrganizerDashboardActivity.this,
                    FrameManagementActivity.class
            );

            startActivity(intent);
        });

        btnOrganizerLogout.setOnClickListener(v -> {
            auth.signOut();
            returnToLogin();
        });
    }

    private void returnToLogin() {
        Intent intent = new Intent(
                this,
                OrganizerLoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
