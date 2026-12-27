package com.ripundra.flashlight;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Objects;

public class MainActivity extends Activity {
    private static final int REQUEST_CAMERA = 41;

    private static final int BG = Color.rgb(7, 17, 31);
    private static final int CARD = Color.rgb(16, 29, 46);
    private static final int CARD_STROKE = Color.rgb(37, 54, 75);
    private static final int TEXT = Color.rgb(241, 245, 251);
    private static final int MUTED = Color.rgb(143, 160, 181);
    private static final int AMBER = Color.rgb(255, 196, 93);
    private static final int AMBER_LIGHT = Color.rgb(255, 225, 160);

    private CameraManager cameraManager;
    private String flashCameraId;
    private int maxTorchStrength = 1;
    private int selectedStrength = 1;
    private int selectedPercent = 100;
    private boolean cameraReady;
    private boolean strengthControlAvailable;
    private boolean flashlightOn;
    private boolean torchCallbackRegistered;

    private CameraManager.TorchCallback torchCallback;

    private FlashButtonView flashButton;
    private TextView topStatus;
    private TextView mainStatus;
    private TextView statusHint;
    private TextView brightnessValue;
    private TextView brightnessNote;
    private SeekBar brightnessSeekBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);

        cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        buildInterface();
        updateInterface();
    }

    private void buildInterface() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(BG);
        scrollView.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(22), dp(24), dp(22), dp(22));
        scrollView.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout brandBlock = new LinearLayout(this);
        brandBlock.setOrientation(LinearLayout.VERTICAL);

        TextView brand = text("LUMEN", 15, TEXT, true);
        brand.setLetterSpacing(0.18f);
        TextView subtitle = text("PERSONAL LIGHT", 9, MUTED, true);
        subtitle.setLetterSpacing(0.2f);
        brandBlock.addView(brand);
        brandBlock.addView(subtitle);

        topStatus = text("ГОТОВ", 10, AMBER_LIGHT, true);
        topStatus.setLetterSpacing(0.08f);
        topStatus.setPadding(dp(13), dp(8), dp(13), dp(8));
        topStatus.setBackground(roundRect(Color.rgb(47, 39, 27), dp(30),
                Color.rgb(91, 72, 43), dp(1)));

        header.addView(brandBlock, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        header.addView(topStatus);
        content.addView(header, matchWrap());

        addSpace(content, 28);

        TextView eyebrow = text("СВЕТ В ОДНО КАСАНИЕ", 10, AMBER, true);
        eyebrow.setLetterSpacing(0.16f);
        content.addView(eyebrow);

        TextView title = text("Твой карманный\nисточник света", 29, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLineSpacing(dp(2), 1.0f);
        LinearLayout.LayoutParams titleParams = wrapWrap();
        titleParams.topMargin = dp(9);
        content.addView(title, titleParams);

        TextView description = text("Простой фонарик. Ничего лишнего.", 13, MUTED, false);
        LinearLayout.LayoutParams descParams = wrapWrap();
        descParams.topMargin = dp(7);
        content.addView(description, descParams);

        addSpace(content, 20);

        flashButton = new FlashButtonView(this);
        flashButton.setOnClickListener(v -> requestPermissionOrToggle());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(dp(244), dp(244));
        buttonParams.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(flashButton, buttonParams);

        mainStatus = text("ФОНАРИК ВЫКЛЮЧЕН", 12, TEXT, true);
        mainStatus.setLetterSpacing(0.1f);
        mainStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mainStatusParams = wrapWrap();
        mainStatusParams.topMargin = dp(2);
        content.addView(mainStatus, mainStatusParams);

        statusHint = text("Нажми на круг, чтобы включить свет", 12, MUTED, false);
        statusHint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = wrapWrap();
        hintParams.topMargin = dp(6);
        content.addView(statusHint, hintParams);

        addSpace(content, 24);

        LinearLayout brightnessCard = new LinearLayout(this);
        brightnessCard.setOrientation(LinearLayout.VERTICAL);
        brightnessCard.setPadding(dp(17), dp(16), dp(17), dp(15));
        brightnessCard.setBackground(roundRect(CARD, dp(22), CARD_STROKE, dp(1)));

        LinearLayout brightnessHeader = new LinearLayout(this);
        brightnessHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView brightnessTitle = text("ЯРКОСТЬ", 11, TEXT, true);
        brightnessTitle.setLetterSpacing(0.12f);
        brightnessValue = text("100%", 19, AMBER_LIGHT, true);

        brightnessHeader.addView(brightnessTitle, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        brightnessHeader.addView(brightnessValue);
        brightnessCard.addView(brightnessHeader);

        brightnessSeekBar = new SeekBar(this);
        brightnessSeekBar.setMax(100);
        brightnessSeekBar.setProgress(selectedPercent);
        brightnessSeekBar.setSplitTrack(false);
        brightnessSeekBar.setPadding(dp(2), dp(10), dp(2), dp(10));
        brightnessSeekBar.setProgressTintList(ColorStateList.valueOf(AMBER));
        brightnessSeekBar.setThumbTintList(ColorStateList.valueOf(AMBER_LIGHT));
        brightnessSeekBar.setProgressBackgroundTintList(
                ColorStateList.valueOf(Color.rgb(53, 67, 84)));
        LinearLayout.LayoutParams seekParams = matchWrap();
        seekParams.topMargin = dp(8);
        brightnessCard.addView(brightnessSeekBar, seekParams);

        LinearLayout scaleLabels = new LinearLayout(this);
        scaleLabels.setGravity(Gravity.CENTER_VERTICAL);
        TextView minLabel = text("МИНИМУМ", 9, MUTED, true);
        minLabel.setLetterSpacing(0.08f);
        TextView maxLabel = text("МАКСИМУМ", 9, MUTED, true);
        maxLabel.setLetterSpacing(0.08f);
        scaleLabels.addView(minLabel, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        scaleLabels.addView(maxLabel);
        brightnessCard.addView(scaleLabels);

        brightnessNote = text("Ползунок меняет мощность вспышки", 11, MUTED, false);
        LinearLayout.LayoutParams noteParams = wrapWrap();
        noteParams.topMargin = dp(12);
        brightnessCard.addView(brightnessNote, noteParams);

        LinearLayout.LayoutParams cardParams = matchWrap();
        content.addView(brightnessCard, cardParams);

        brightnessSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                selectedPercent = Math.max(1, progress);
                brightnessValue.setText(selectedPercent + "%");
                if (fromUser && cameraReady && strengthControlAvailable) {
                    selectedStrength = strengthFromPercent(selectedPercent);
                    applyStrength();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                if (!cameraReady) {
                    statusHint.setText("Сначала нажми на кнопку фонарика");
                }
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (cameraReady && strengthControlAvailable) {
                    selectedStrength = strengthFromPercent(selectedPercent);
                    applyStrength();
                }
            }
        });

        addSpace(content, 15);
        TextView footer = text("LUMEN  •  БЕЗ РЕКЛАМЫ  •  БЕЗ ЛИШНИХ РАЗРЕШЕНИЙ",
                9, Color.rgb(91, 108, 128), true);
        footer.setGravity(Gravity.CENTER);
        footer.setLetterSpacing(0.04f);
        content.addView(footer);

        setContentView(scrollView);
    }

    private void requestPermissionOrToggle() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
            return;
        }
        if (!cameraReady) {
            discoverFlash();
        }
        toggleFlashlight();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_CAMERA) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            discoverFlash();
            toggleFlashlight();
        } else {
            statusHint.setText("Без разрешения камеры фонарик не запустить");
            Toast.makeText(this, "Разреши доступ к камере для управления вспышкой",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void discoverFlash() {
        cameraReady = false;
        flashCameraId = null;
        maxTorchStrength = 1;
        strengthControlAvailable = false;

        try {
            String fallbackId = null;
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(id);
                Boolean hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (!Boolean.TRUE.equals(hasFlash)) {
                    continue;
                }

                Integer lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                    flashCameraId = id;
                    break;
                }
                if (fallbackId == null) {
                    fallbackId = id;
                }
            }

            if (flashCameraId == null) {
                flashCameraId = fallbackId;
            }

            if (flashCameraId == null) {
                statusHint.setText("На устройстве не найдена вспышка камеры");
                updateInterface();
                return;
            }

            CameraCharacteristics selected =
                    cameraManager.getCameraCharacteristics(flashCameraId);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Integer maximum = selected.get(
                        CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                maxTorchStrength = maximum == null ? 1 : Math.max(1, maximum);
            }

            strengthControlAvailable =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            && maxTorchStrength > 1;

            selectedStrength = maxTorchStrength;
            cameraReady = true;
            registerTorchCallback();

            brightnessSeekBar.setEnabled(strengthControlAvailable);
            brightnessSeekBar.setProgress(100);
            brightnessNote.setText(strengthControlAvailable
                    ? "Изменения применяются сразу, даже когда фонарик включён"
                    : "На этой вспышке доступно только включение и выключение");
            updateInterface();
        } catch (CameraAccessException | SecurityException | IllegalArgumentException error) {
            statusHint.setText("Не удалось получить доступ к вспышке");
            Toast.makeText(this, "Ошибка доступа к камере: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
            updateInterface();
        }
    }

    private void registerTorchCallback() {
        if (torchCallbackRegistered || cameraManager == null) {
            return;
        }
        torchCallback = new CameraManager.TorchCallback() {
            @Override
            public void onTorchModeChanged(String cameraId, boolean enabled) {
                if (Objects.equals(cameraId, flashCameraId)) {
                    flashlightOn = enabled;
                    runOnUiThread(MainActivity.this::updateInterface);
                }
            }

            @Override
            public void onTorchModeUnavailable(String cameraId) {
                if (Objects.equals(cameraId, flashCameraId)) {
                    flashlightOn = false;
                    runOnUiThread(MainActivity.this::updateInterface);
                }
            }
        };
        cameraManager.registerTorchCallback(torchCallback, new Handler(Looper.getMainLooper()));
        torchCallbackRegistered = true;
    }

    private void toggleFlashlight() {
        if (!cameraReady || flashCameraId == null) {
            Toast.makeText(this, "Не удалось найти вспышку устройства", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            if (flashlightOn) {
                cameraManager.setTorchMode(flashCameraId, false);
                flashlightOn = false;
            } else if (strengthControlAvailable) {
                selectedStrength = strengthFromPercent(selectedPercent);
                cameraManager.turnOnTorchWithStrengthLevel(flashCameraId, selectedStrength);
                flashlightOn = true;
            } else {
                cameraManager.setTorchMode(flashCameraId, true);
                flashlightOn = true;
            }
            updateInterface();
        } catch (CameraAccessException | IllegalArgumentException | SecurityException error) {
            statusHint.setText("Вспышка сейчас недоступна");
            Toast.makeText(this, "Не удалось переключить фонарик: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
            updateInterface();
        }
    }

    private int strengthFromPercent(int percent) {
        if (maxTorchStrength <= 1) {
            return 1;
        }
        float fraction = Math.max(1, Math.min(100, percent)) / 100f;
        return Math.max(1, Math.min(maxTorchStrength,
                1 + Math.round(fraction * (maxTorchStrength - 1))));
    }

    private void applyStrength() {
        if (!flashlightOn || !cameraReady || !strengthControlAvailable) {
            return;
        }
        try {
            cameraManager.turnOnTorchWithStrengthLevel(flashCameraId, selectedStrength);
        } catch (CameraAccessException | IllegalArgumentException | SecurityException error) {
            statusHint.setText("Не удалось изменить яркость вспышки");
            updateInterface();
        }
    }

    private void updateInterface() {
        if (flashButton == null) {
            return;
        }

        flashButton.setFlashlightOn(flashlightOn);
        mainStatus.setText(flashlightOn ? "ФОНАРИК ВКЛЮЧЁН" : "ФОНАРИК ВЫКЛЮЧЕН");
        mainStatus.setTextColor(flashlightOn ? AMBER_LIGHT : TEXT);

        topStatus.setText(flashlightOn ? "АКТИВЕН" : "ГОТОВ");
        topStatus.setTextColor(flashlightOn ? AMBER_LIGHT : MUTED);
        topStatus.setBackground(roundRect(
                flashlightOn ? Color.rgb(58, 45, 25) : Color.rgb(25, 39, 56),
                dp(30),
                flashlightOn ? Color.rgb(116, 87, 42) : CARD_STROKE,
                dp(1)));

        if (cameraReady) {
            statusHint.setText(flashlightOn
                    ? "Свет включён · нажми на круг, чтобы выключить"
                    : "Нажми на круг, чтобы включить свет");
        } else if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && flashCameraId == null) {
            // Keep the specific hardware/permission message set by discoverFlash().
        }

        brightnessSeekBar.setEnabled(cameraReady && strengthControlAvailable);
        brightnessValue.setText(strengthControlAvailable ? selectedPercent + "%" : "—");
        brightnessValue.setTextColor(strengthControlAvailable ? AMBER_LIGHT : MUTED);
        if (!cameraReady) {
            brightnessNote.setText("Нажми на кнопку фонарика, чтобы начать");
        }
    }

    @Override
    protected void onDestroy() {
        if (torchCallbackRegistered && cameraManager != null && torchCallback != null) {
            try {
                cameraManager.unregisterTorchCallback(torchCallback);
            } catch (Exception ignored) {
                // Activity is already shutting down.
            }
            torchCallbackRegistered = false;
        }

        if (isFinishing() && flashlightOn && flashCameraId != null && cameraManager != null) {
            try {
                cameraManager.setTorchMode(flashCameraId, false);
            } catch (Exception ignored) {
                // The camera service may already have released the device.
            }
        }
        super.onDestroy();
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setTypeface(android.graphics.Typeface.create(
                "sans-serif", bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        return view;
    }

    private void addSpace(LinearLayout parent, int heightDp) {
        Space space = new Space(this);
        parent.addView(space, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private GradientDrawable roundRect(int fill, int radius, int stroke, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) {
            drawable.setStroke(strokeWidth, stroke);
        }
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class FlashButtonView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on;

        FlashButtonView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setFocusable(true);
            setClickable(true);
            setContentDescription("Включить фонарик");
        }

        void setFlashlightOn(boolean value) {
            on = value;
            setContentDescription(value ? "Выключить фонарик" : "Включить фонарик");
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) * 0.335f;
            int glow = on ? Color.argb(75, 255, 183, 73) : Color.argb(28, 73, 127, 190);

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(cx, cy, radius * 2.05f,
                    new int[]{glow, Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius * 2.05f, paint);
            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.3f));
            paint.setColor(on ? Color.rgb(161, 119, 53) : Color.rgb(47, 69, 94));
            canvas.drawCircle(cx, cy, radius + dp(17), paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(cx - radius * 0.2f, cy - radius * 0.28f,
                    radius * 1.55f,
                    on
                            ? new int[]{Color.rgb(255, 218, 145), Color.rgb(220, 145, 52), Color.rgb(105, 68, 34)}
                            : new int[]{Color.rgb(49, 77, 108), Color.rgb(25, 46, 70), Color.rgb(13, 27, 45)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(on ? Color.rgb(255, 230, 181) : Color.rgb(82, 111, 143));
            canvas.drawCircle(cx, cy, radius - dp(1), paint);

            float iconScale = radius / 88f;
            canvas.save();
            canvas.translate(cx, cy - dp(1));
            canvas.scale(iconScale, iconScale);

            paint.setColor(on ? Color.rgb(75, 50, 25) : Color.rgb(226, 237, 248));
            paint.setStrokeWidth(5.5f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);

            Path bulb = new Path();
            bulb.moveTo(0, -30);
            bulb.cubicTo(-18, -30, -28, -17, -28, -2);
            bulb.cubicTo(-28, 10, -18, 17, -14, 25);
            bulb.lineTo(14, 25);
            bulb.cubicTo(18, 17, 28, 10, 28, -2);
            bulb.cubicTo(28, -17, 18, -30, 0, -30);
            canvas.drawPath(bulb, paint);

            canvas.drawLine(-12, 31, 12, 31, paint);
            canvas.drawLine(-9, 39, 9, 39, paint);

            if (on) {
                paint.setStrokeWidth(4.5f);
                canvas.drawLine(0, -51, 0, -43, paint);
                canvas.drawLine(-43, -30, -37, -24, paint);
                canvas.drawLine(43, -30, 37, -24, paint);
                canvas.drawLine(-52, 1, -43, 1, paint);
                canvas.drawLine(52, 1, 43, 1, paint);
            }

            canvas.restore();
        }
    }
}
