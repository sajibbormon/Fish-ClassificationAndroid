package com.fishclassification;


import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;

public class ResultActivity extends AppCompatActivity {

    ImageView resultImage;
    TextView tvPredLabel, tvConfidence;
    Button btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);
        resultImage = findViewById(R.id.resultImage);
        tvPredLabel = findViewById(R.id.tvPredLabel);
        tvConfidence = findViewById(R.id.tvConfidence);
        btnBack = findViewById(R.id.btnBack);

        Intent intent = getIntent();
        float[] predictions = intent.getFloatArrayExtra("predictions");
        ArrayList<String> classNames = intent.getStringArrayListExtra("classNames");
        String imageUriStr = intent.getStringExtra("imageUri");

        if (predictions != null && classNames != null) {
            int best = 0;
            float bestScore = predictions[0];
            for (int i = 1; i < predictions.length; i++) {
                if (predictions[i] > bestScore) {
                    bestScore = predictions[i];
                    best = i;
                }
            }
            tvPredLabel.setText("Predicted: " + classNames.get(best));
            tvConfidence.setText(String.format("Confidence: %.2f%%", bestScore * 100f));
        }

        if (imageUriStr != null && !imageUriStr.isEmpty()) {
            try {
                Uri uri = Uri.parse(imageUriStr);
                InputStream is = getContentResolver().openInputStream(uri);
                Bitmap bmp = BitmapFactory.decodeStream(is);
                resultImage.setImageBitmap(bmp);
            } catch (Exception e) {
                // if the imageUri was empty or failed, leave blank
            }
        }

        btnBack.setOnClickListener(v -> finish());
    }
}

