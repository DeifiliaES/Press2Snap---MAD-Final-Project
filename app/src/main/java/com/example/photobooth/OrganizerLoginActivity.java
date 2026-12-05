package com.example.photobooth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class OrganizerLoginActivity extends AppCompatActivity {

    private EditText etOrganizerEmail, etOrganizerPassword;
    private Button btnOrganizerLogin;

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_organizer_login);

        etOrganizerEmail = findViewById(R.id.etOrganizerEmail);
        etOrganizerPassword = findViewById(R.id.etOrganizerPassword);
        btnOrganizerLogin = findViewById(R.id.btnOrganizerLogin);

        auth = FirebaseAuth.getInstance();

        btnOrganizerLogin.setOnClickListener(v -> loginOrganizer());
    }

    private void loginOrganizer() {

        String email = etOrganizerEmail.getText()
                .toString().trim();

        String password = etOrganizerPassword.getText()
                .toString().trim();

        if (email.isEmpty()) {
            etOrganizerEmail.setError("Enter your email");
            return;
        }

        if (password.isEmpty()) {
            etOrganizerPassword.setError("Enter your password");
            return;
        }

        btnOrganizerLogin.setEnabled(false);

        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    btnOrganizerLogin.setEnabled(true);

                    if (task.isSuccessful()) {
                        String uid = auth.getCurrentUser() != null ? auth.getCurrentUser().getUid() : "";

                        FirebaseFirestore.getInstance()
                                .collection("userRoles")
                                .document(uid)
                                .get()
                                .addOnSuccessListener(document -> {

                                    if (document.exists()) {

                                        String role = document.getString("role");

                                        if ("organizer".equals(role)) {

                                            Intent intent = new Intent(
                                                    OrganizerLoginActivity.this,
                                                    OrganizerDashboardActivity.class
                                            );

                                            intent.setFlags(
                                                    Intent.FLAG_ACTIVITY_NEW_TASK |
                                                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                                            );

                                            startActivity(intent);
                                            finish();

                                        } else {
                                            auth.signOut();

                                            Toast.makeText(
                                                    OrganizerLoginActivity.this,
                                                    "Access denied. Organizer account required.",
                                                    Toast.LENGTH_LONG
                                            ).show();
                                        }

                                    } else {
                                        auth.signOut();

                                        Toast.makeText(
                                                OrganizerLoginActivity.this,
                                                "Your account has not been approved as an organizer.",
                                                Toast.LENGTH_LONG
                                        ).show();
                                    }

                                })
                                .addOnFailureListener(e -> {

                                    auth.signOut();

                                    Toast.makeText(
                                            OrganizerLoginActivity.this,
                                            "Unable to verify your role: " + e.getMessage(),
                                            Toast.LENGTH_LONG
                                    ).show();
                                });

                    } else {
                        Toast.makeText(
                                OrganizerLoginActivity.this,
                                "Login failed: " + (task.getException() != null ? task.getException().getMessage() : "Authentication error"),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }
}
