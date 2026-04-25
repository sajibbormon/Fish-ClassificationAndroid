package com.fishclassification;



import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.tensorflow.lite.Interpreter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_GALLERY = 1001;
    private static final int REQ_CAMERA = 1002;
    private static final int REQ_PERM = 2000;

    CardView cardGallery, cardCamera, cardFishInfo, cardHowTo, cardAbout;
    LinearLayout selectedArea;
    ImageView previewImage;
    Button btnClassify, btnRemove;

    Uri cameraImageUri;
    Bitmap selectedBitmap;

    Interpreter tflite;
    List<String> classNames;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cardGallery = findViewById(R.id.cardGallery);
        cardCamera = findViewById(R.id.cardCamera);
        cardFishInfo = findViewById(R.id.cardFishInfo);
        cardHowTo = findViewById(R.id.cardHowTo);
        cardAbout = findViewById(R.id.cardAbout);

        selectedArea = findViewById(R.id.selectedArea);
        previewImage = findViewById(R.id.previewImage);
        btnClassify = findViewById(R.id.btnClassify);
        btnRemove = findViewById(R.id.btnRemove);

        // load class names from assets or hardcode the list you gave:
        classNames = loadClassNames();

        // Load tflite model
        try {
            tflite = new Interpreter(FileUtil.loadMappedFile(this, "fish_model.tflite"));
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to load model: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }

        // Tile click listeners
        cardGallery.setOnClickListener(v -> {
            if (!checkAndRequestPermissions()) return;
            openGallery();
        });

        cardCamera.setOnClickListener(v -> {
            if (!checkAndRequestPermissions()) return;
            openCamera();
        });

        cardFishInfo.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, FishInfoActivity.class));
        });

        cardHowTo.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, HowToActivity.class)));

        cardAbout.setOnClickListener(v -> startActivity(new Intent(MainActivity.this, AboutActivity.class)));

        btnRemove.setOnClickListener(v -> {
            selectedBitmap = null;
            selectedArea.setVisibility(View.GONE);
            previewImage.setImageDrawable(null);
        });

        btnClassify.setOnClickListener(v -> {
            if (selectedBitmap == null) {
                Toast.makeText(MainActivity.this, "Select an image first", Toast.LENGTH_SHORT).show();
                return;
            }
            // Preprocess and run tflite
            float[] results = doTfliteInference(selectedBitmap);
            // send to result activity
            Intent intent = new Intent(MainActivity.this, ResultActivity.class);
            intent.putExtra("predictions", results);
            intent.putExtra("imageUri", cameraImageUri != null ? cameraImageUri.toString() : "");
            // also pass class names as String array
            intent.putStringArrayListExtra("classNames", new ArrayList<>(classNames));
            startActivity(intent);
        });
    }

    // ---------------------------
    // Helper: load class names
    // ---------------------------
    private List<String> loadClassNames() {
        // you provided an explicit list — use it here in this order:
        String[] names = new String[]{
                "Aair","Black Roi","Boal","Chapila","Common Carp","DeshiPuti","Foli","Grass Carp",
                "Ilish","KalBaush","Katla","Koi","Magur","Mirror Carp","Mrigel","Nile Telapiya",
                "Pabda","Pangas","Puti","Rui","Shing","Shol","Shorputi","Silver Carp",
                "Taki","Tarabaim","Telapiya","Tengra"
        };
        List<String> out = new ArrayList<>();
        for (String s : names) out.add(s);
        return out;
    }

    // ---------------------------
    // Permissions
    // ---------------------------
    private boolean checkAndRequestPermissions() {
        List<String> needed = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.CAMERA);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), REQ_PERM);
            return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == REQ_PERM) {
            boolean ok = true;
            for (int r : grantResults) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
            if (!ok) Toast.makeText(this, "Permissions are required", Toast.LENGTH_SHORT).show();
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    // ---------------------------
    // Gallery & Camera Intents
    // ---------------------------
    private void openGallery() {
        Intent i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(i, REQ_GALLERY);
    }

    private void openCamera() {
        Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
            try {
                File photoFile = createImageFile();
                if (photoFile != null) {
                    cameraImageUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                    startActivityForResult(takePictureIntent, REQ_CAMERA);
                }
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
    }

    private File createImageFile() throws IOException {
        String fileName = "IMG_" + UUID.randomUUID().toString();
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile(fileName, ".jpg", storageDir);
        return image;
    }

    // ---------------------------
    // Handle results
    // ---------------------------
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        try {
            if (requestCode == REQ_GALLERY && resultCode == Activity.RESULT_OK && data != null) {
                Uri imageUri = data.getData();
                if (imageUri != null) {
                    InputStream is = getContentResolver().openInputStream(imageUri);
                    selectedBitmap = BitmapFactory.decodeStream(is);
                    if (is != null) is.close();
                    cameraImageUri = imageUri; // reuse field for passing to result activity (optional)
                    showSelectedImage();
                }
            } else if (requestCode == REQ_CAMERA && resultCode == Activity.RESULT_OK) {
                // cameraImageUri was set before launching camera
                if (cameraImageUri != null) {
                    InputStream is = getContentResolver().openInputStream(cameraImageUri);
                    selectedBitmap = BitmapFactory.decodeStream(is);
                    if (is != null) is.close();
                    showSelectedImage();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to load image: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showSelectedImage() {
        if (selectedBitmap == null) return;
        previewImage.setImageBitmap(selectedBitmap);
        selectedArea.setVisibility(View.VISIBLE);
    }

    // ---------------------------
    // TFLite inference
    // ---------------------------
    private float[] doTfliteInference(Bitmap srcBmp) {
        // Resize to 224x224
        Bitmap bmp = Bitmap.createScaledBitmap(srcBmp, 224, 224, true);

        // Prepare input as float32 normalized to [-1,1]
        ByteBuffer input = FileUtil.convertBitmapToByteBuffer(bmp);

        // Prepare output
        float[][] output = new float[1][classNames.size()];

        tflite.run(input, output);

        // optionally apply softmax if not already softmaxed (assume model outputs probabilities)
        return output[0];
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tflite != null) tflite.close();
    }
}
