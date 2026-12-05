package com.example.photobooth;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EventManagementActivity extends AppCompatActivity {

    private EditText etEventName, etEventPin;
    private Button btnCreateEvent;
    private ListView lvEvents;
    private TextView tvEventInstructions;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private final List<DocumentSnapshot> eventDocuments =
            new ArrayList<>();

    private ArrayAdapter<String> adapter;

    private final List<String> eventDisplayList =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_management);

        etEventName = findViewById(R.id.etEventName);
        etEventPin = findViewById(R.id.etEventPin);
        btnCreateEvent = findViewById(R.id.btnCreateEvent);
        lvEvents = findViewById(R.id.lvEvents);
        tvEventInstructions = findViewById(R.id.tvEventInstructions);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                eventDisplayList
        );

        lvEvents.setAdapter(adapter);

        btnCreateEvent.setOnClickListener(v -> createEvent());

        lvEvents.setOnItemClickListener((parent, view, position, id) -> {
            toggleEventStatus(position);
        });

        lvEvents.setOnItemLongClickListener(
                (parent, view, position, id) -> {
                    confirmDeleteEvent(position);
                    return true;
                }
        );

        loadEvents();
    }

    private void createEvent() {

        String eventName = etEventName.getText()
                .toString().trim();

        String eventPin = etEventPin.getText()
                .toString().trim();

        if (eventName.isEmpty()) {
            etEventName.setError("Enter an event name");
            return;
        }

        if (eventPin.isEmpty()) {
            etEventPin.setError("Enter an event PIN");
            return;
        }

        if (eventPin.length() < 4) {
            etEventPin.setError("PIN must contain at least 4 digits");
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

        String organizerUid = auth.getCurrentUser().getUid();

        Map<String, Object> event = new HashMap<>();

        event.put("eventName", eventName);
        event.put("eventPin", eventPin);
        event.put("isActive", true);
        event.put("organizerUid", organizerUid);
        event.put("createdAt", FieldValue.serverTimestamp());

        btnCreateEvent.setEnabled(false);

        db.collection("events")
                .add(event)
                .addOnSuccessListener(documentReference -> {

                    btnCreateEvent.setEnabled(true);

                    etEventName.setText("");
                    etEventPin.setText("");

                    Toast.makeText(
                            this,
                            "Event created successfully!",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadEvents();
                })
                .addOnFailureListener(e -> {

                    btnCreateEvent.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Failed to create event: " +
                                    e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void loadEvents() {

        if (auth.getCurrentUser() == null) {
            return;
        }

        String organizerUid = auth.getCurrentUser().getUid();

        tvEventInstructions.setText("Loading your events...");

        db.collection("events")
                .whereEqualTo("organizerUid", organizerUid)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    eventDocuments.clear();
                    eventDisplayList.clear();

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        eventDocuments.add(document);

                        String name = document.getString("eventName");
                        Boolean active = document.getBoolean("isActive");

                        if (name == null) {
                            name = "Unnamed event";
                        }

                        boolean isActive =
                                Boolean.TRUE.equals(active);

                        String status = isActive
                                ? "ACTIVE"
                                : "INACTIVE";

                        eventDisplayList.add(
                                name + "\nStatus: " + status
                        );
                    }

                    adapter.notifyDataSetChanged();

                    if (eventDisplayList.isEmpty()) {
                        tvEventInstructions.setText(
                                "You haven't created any events yet."
                        );
                    } else {
                        tvEventInstructions.setText(
                                "Tap an event to change its status. " +
                                        "Long press to delete."
                        );
                    }
                })
                .addOnFailureListener(e -> {

                    tvEventInstructions.setText(
                            "Unable to load events."
                    );

                    Toast.makeText(
                            this,
                            "Failed to load events: " +
                                    e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void toggleEventStatus(int position) {

        if (position < 0 || position >= eventDocuments.size()) {
            return;
        }

        DocumentSnapshot selectedEvent =
                eventDocuments.get(position);

        Boolean active = selectedEvent.getBoolean("isActive");

        boolean currentStatus = Boolean.TRUE.equals(active);
        boolean newStatus = !currentStatus;

        db.collection("events")
                .document(selectedEvent.getId())
                .update("isActive", newStatus)
                .addOnSuccessListener(unused -> {

                    Toast.makeText(
                            this,
                            newStatus
                                    ? "Event activated!"
                                    : "Event deactivated!",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadEvents();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Failed to update event: " +
                                    e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void confirmDeleteEvent(int position) {

        if (position < 0 || position >= eventDocuments.size()) {
            return;
        }

        DocumentSnapshot selectedEvent =
                eventDocuments.get(position);

        String eventName = selectedEvent.getString("eventName");

        new AlertDialog.Builder(this)
                .setTitle("Delete Event")
                .setMessage(
                        "Are you sure you want to delete " +
                                eventName + "?"
                )
                .setPositiveButton("Delete", (dialog, which) -> {

                    db.collection("events")
                            .document(selectedEvent.getId())
                            .delete()
                            .addOnSuccessListener(unused -> {

                                Toast.makeText(
                                        this,
                                        "Event deleted successfully!",
                                        Toast.LENGTH_SHORT
                                ).show();

                                loadEvents();
                            })
                            .addOnFailureListener(e -> {

                                Toast.makeText(
                                        this,
                                        "Failed to delete event: " +
                                                e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
