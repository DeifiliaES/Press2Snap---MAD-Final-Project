package com.example.photobooth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private Button btnStudent, btnOrganizer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnStudent = findViewById(R.id.btnStudent);
        btnOrganizer = findViewById(R.id.btnOrganizer);

        btnStudent.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    StudentActivity.class
            );

            startActivity(intent);
        });

        btnOrganizer.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    OrganizerLoginActivity.class
            );

            startActivity(intent);
        });
    }
}
