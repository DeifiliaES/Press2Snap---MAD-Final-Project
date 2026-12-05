package com.example.photobooth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class StudentActivity extends AppCompatActivity {

    private EditText etStudentName, etEventPin;
    private Spinner spEvent;
    private RadioGroup rgPhotoLayout;
    private CheckBox cbConsent;
    private Button btnContinue;

    private FirebaseFirestore db;

    private final List<DocumentSnapshot> eventDocuments =
            new ArrayList<>();

    private boolean eventsLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student);

        etStudentName = findViewById(R.id.etStudentName);
        etEventPin = findViewById(R.id.etEventPin);
        spEvent = findViewById(R.id.spEvent);
        rgPhotoLayout = findViewById(R.id.rgPhotoLayout);
        cbConsent = findViewById(R.id.cbConsent);
        btnContinue = findViewById(R.id.btnContinue);

        db = FirebaseFirestore.getInstance();
        loadEvents();
        btnContinue.setOnClickListener(v -> verifyEvent());
    }

    private void loadEvents() {

        List<String> eventNames = new ArrayList<>();
        eventNames.add("Loading events...");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                eventNames
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spEvent.setAdapter(adapter);

        db.collection("events")
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    eventDocuments.clear();
                    eventNames.clear();

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        eventDocuments.add(document);

                        String name = document.getString("eventName");

                        if (name != null) {
                            eventNames.add(name);
                        }
                    }

                    if (eventNames.isEmpty()) {
                        eventNames.add("No active events found");
                        eventsLoaded = false;
                    } else {
                        eventsLoaded = true;
                    }

                    ArrayAdapter<String> newAdapter =
                            new ArrayAdapter<>(
                                    StudentActivity.this,
                                    android.R.layout.simple_spinner_item,
                                    eventNames
                            );

                    newAdapter.setDropDownViewResource(
                            android.R.layout.simple_spinner_dropdown_item
                    );

                    spEvent.setAdapter(newAdapter);
                })
                .addOnFailureListener(e -> {
                    eventsLoaded = false;

                    Toast.makeText(
                            StudentActivity.this,
                            "Failed to load events: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void verifyEvent() {
            String studentName =
                    etStudentName.getText().toString().trim();

            String enteredPin =
                    etEventPin.getText().toString().trim();

            if (studentName.isEmpty()) {
                etStudentName.setError("Please enter your name");
                etStudentName.requestFocus();
                return;
            }

            if (!eventsLoaded || eventDocuments.isEmpty()) {
                Toast.makeText(
                        this,
                        "No active events available. Please try again.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            if (enteredPin.isEmpty()) {
                etEventPin.setError("Please enter the event PIN");
                etEventPin.requestFocus();
                return;
            }

            if (!cbConsent.isChecked()) {
                Toast.makeText(
                        this,
                        "Please agree before continuing.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            int selectedPosition = spEvent.getSelectedItemPosition();

            if (selectedPosition < 0 ||
                    selectedPosition >= eventDocuments.size()) {

                Toast.makeText(
                        this,
                        "Please select a valid event.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            DocumentSnapshot selectedEvent =
                    eventDocuments.get(selectedPosition);

            String correctPin = selectedEvent.getString("eventPin");

            if (correctPin == null) {
                Toast.makeText(
                        this,
                        "Event PIN is not configured.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            if (enteredPin.equals(correctPin)) {

                String eventName =
                        selectedEvent.getString("eventName");

                int selectedLayout =
                        rgPhotoLayout.getCheckedRadioButtonId();

                String photoLayout;

                if (selectedLayout == R.id.rbTwoPhotos) {
                    photoLayout = "2";
                } else if (selectedLayout == R.id.rbSixPhotos) {
                    photoLayout = "6";
                } else {
                    photoLayout = "4";
                }

                Toast.makeText(
                        StudentActivity.this,
                        "Welcome, " + studentName +
                                "! Event verified: " + eventName,
                        Toast.LENGTH_LONG
                ).show();

                Intent intent = new Intent(
                        StudentActivity.this,
                        FrameSelectionActivity.class
                );

                intent.putExtra(
                        "eventId",
                        selectedEvent.getId()
                );

                intent.putExtra(
                        "eventName",
                        eventName
                );

                intent.putExtra(
                        "photoLayout",
                        photoLayout
                );

                intent.putExtra(
                        "studentName",
                        studentName
                );

                startActivity(intent);

            } else {

                etEventPin.setError("Incorrect event PIN");

                Toast.makeText(
                        StudentActivity.this,
                        "Incorrect PIN. Please try again.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }

    }