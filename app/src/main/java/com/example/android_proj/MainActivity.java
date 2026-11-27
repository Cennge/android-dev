package com.example.android_proj;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Екран з прапором США, який малює UsaFlagView (лише примітиви Canvas). */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }
}
