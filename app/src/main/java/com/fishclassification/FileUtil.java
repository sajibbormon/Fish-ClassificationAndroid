package com.fishclassification;


import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.MappedByteBuffer;

public class FileUtil {

    // Map model file from assets for Interpreter
    public static MappedByteBuffer loadMappedFile(Context context, String modelPath) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(modelPath);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    // Convert bitmap to ByteBuffer in float32 with normalization [-1,1]
    public static ByteBuffer convertBitmapToByteBuffer(Bitmap bitmap) {
        int inputSize = 224;
        ByteBuffer byteBuffer = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3);
        byteBuffer.order(java.nio.ByteOrder.nativeOrder());
        int[] intValues = new int[inputSize * inputSize];
        bitmap.getPixels(intValues, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());

        // DenseNet expects BGR and normalization to [-1, 1]
        for (int i = 0; i < inputSize * inputSize; ++i) {
            int val = intValues[i];

            float r = ((val >> 16) & 0xFF);
            float g = ((val >> 8) & 0xFF);
            float b = (val & 0xFF);

            // Convert RGB → BGR order for DenseNet
            float bf = (b / 127.5f) - 1.0f;
            float gf = (g / 127.5f) - 1.0f;
            float rf = (r / 127.5f) - 1.0f;

            // Write in BGR order
            byteBuffer.putFloat(bf);
            byteBuffer.putFloat(gf);
            byteBuffer.putFloat(rf);
        }

        byteBuffer.rewind();
        return byteBuffer;
    }

}
