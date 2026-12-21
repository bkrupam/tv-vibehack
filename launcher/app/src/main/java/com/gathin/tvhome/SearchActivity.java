package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.Manifest;
import android.content.pm.PackageManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;

/** A search field and posters. Availability loads on each card; selection opens an installed app. */
public class SearchActivity extends Activity {
    private static final int VOICE_PERMISSION = 6101;
    static final String EXTRA_START_VOICE = "com.gathin.tvhome.START_VOICE";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final ExecutorService providers = Executors.newFixedThreadPool(3);
    private final ExecutorService images = Executors.newFixedThreadPool(2);
    private final Runnable debounce = () -> search(false);
    private EditText input;
    private ImageView microphone;
    private boolean voicePending;
    private SpeechRecognizer recognizer;
    private final Runnable voiceTimeout = () -> {
        if (!voicePending) return;
        finishVoice();
        Toast.makeText(this, R.string.search_voice_retry, Toast.LENGTH_SHORT).show();
    };
    private TextView status;
    private LinearLayout content;
    private ScrollView scroll;
    private ProgressBar loading;
    private Typeface font;
    private View firstCard;
    private volatile int generation;
    private String currentQuery = "";
    private boolean focusWhenLoaded;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        font = getResources().getFont(R.font.outfit);
        LinearLayout page = column();
        page.setBackgroundColor(Color.BLACK);
        page.setPadding(dp(56), dp(38), dp(56), 0);
        setContentView(page);

        input = new EditText(this);
        input.setId(View.generateViewId());
        input.setTextSize(22);
        input.setTypeface(font);
        input.setFontVariationSettings("'wght' 400");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFFB8B8B8);
        input.setHint(R.string.search_movies);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setPadding(dp(20), 0, dp(20), 0);
        input.setBackgroundResource(R.drawable.pill_bg);
        input.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        input.setCompoundDrawablePadding(dp(14));
        input.setOnFocusChangeListener((v, focused) -> {
            int color = focused ? Color.BLACK : Color.WHITE;
            input.setTextColor(color);
            input.setHintTextColor(focused ? 0xFF555555 : 0xFFB8B8B8);
            input.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(color));
        });
        LinearLayout searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.addView(input, new LinearLayout.LayoutParams(0, dp(54), 1));
        microphone = new ImageView(this);
        microphone.setId(View.generateViewId());
        microphone.setImageResource(R.drawable.ic_mic);
        microphone.setContentDescription(getString(R.string.search_voice));
        microphone.setTooltipText(getString(R.string.search_voice));
        microphone.setPadding(dp(15), dp(15), dp(15), dp(15));
        microphone.setBackgroundResource(R.drawable.pill_bg);
        microphone.setImageTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        microphone.setFocusable(true);
        microphone.setFocusableInTouchMode(true);
        microphone.setClickable(true);
        microphone.setOnFocusChangeListener((v, focused) -> updateVoiceButton());
        microphone.setOnClickListener(v -> {
            if (voicePending) { finishVoice(); resumeTypedSearch(); }
            else startVoiceInput();
        });
        microphone.setNextFocusLeftId(input.getId());
        input.setNextFocusRightId(microphone.getId());
        LinearLayout.LayoutParams micParams = new LinearLayout.LayoutParams(dp(54), dp(54));
        micParams.leftMargin = dp(10);
        searchBar.addView(microphone, micParams);
        page.addView(searchBar);
        loading = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loading.setIndeterminate(true);
        loading.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFB0B0B0));
        loading.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(2));
        progressParams.setMargins(dp(20), dp(12), dp(20), 0);
        page.addView(loading, progressParams);
        status = text("", 17, 0xFFBBBBBB);
        status.setPadding(0, dp(22), 0, 0);
        status.setVisibility(View.GONE);
        page.addView(status);
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = column();
        content.setClipChildren(false);
        content.setPadding(0, dp(18), 0, dp(28));
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                ui.removeCallbacks(debounce);
                // Invalidate the old query immediately, including its in-flight provider callbacks.
                generation++;
                currentQuery = "";
                firstCard = null;
                content.removeAllViews();
                status.setVisibility(View.GONE);
                loading.setVisibility(View.INVISIBLE);
                if (s.toString().trim().isEmpty()) return;
                ui.postDelayed(debounce, 650);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH || (event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_UP)) {
                ui.removeCallbacks(debounce);
                search(true); return true;
            }
            return false;
        });
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        microphone.requestFocus();
        if (state != null) input.setText(state.getString("query", ""));
        if (state == null && getIntent().getBooleanExtra(EXTRA_START_VOICE, false)) {
            ui.post(this::startVoiceInput);
        }
    }

    private void startVoiceInput() {
        if (voicePending || isFinishing() || isDestroyed()) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, VOICE_PERMISSION);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, R.string.search_voice_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        ui.removeCallbacks(debounce);
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(input.getWindowToken(), 0);
        final SpeechRecognizer session = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer = session;
        voicePending = true;
        updateVoiceButton();
        input.setHint(R.string.search_voice_listening);
        session.setRecognitionListener(new RecognitionListener() {
            private boolean current() { return voicePending && recognizer == session; }
            @Override public void onReadyForSpeech(Bundle params) {
                if (!current()) return;
                android.util.Log.i("TvMovieSearch", "Voice ready");
                ui.removeCallbacks(voiceTimeout);
                ui.postDelayed(voiceTimeout, 15_000);
            }
            @Override public void onBeginningOfSpeech() {
                if (current()) android.util.Log.i("TvMovieSearch", "Voice input detected");
            }
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {
                if (current()) input.setHint(R.string.search_voice_recognizing);
            }
            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
            @Override public void onError(int error) {
                if (!current()) return;
                android.util.Log.w("TvMovieSearch", "Voice error: " + error);
                finishVoice();
                int message = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                        ? R.string.search_voice_permission : error == SpeechRecognizer.ERROR_NETWORK
                        || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                        ? R.string.search_voice_network : R.string.search_voice_retry;
                Toast.makeText(SearchActivity.this, message, Toast.LENGTH_LONG).show();
                resumeTypedSearch();
            }
            @Override public void onResults(Bundle results) {
                if (!current()) return;
                finishVoice();
                ArrayList<String> phrases = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (phrases != null) for (String phrase : phrases) {
                    if (phrase == null || phrase.trim().isEmpty()) continue;
                    input.setText(phrase.trim());
                    input.setSelection(input.length());
                    ui.removeCallbacks(debounce);
                    search(true);
                    return;
                }
                Toast.makeText(SearchActivity.this, R.string.search_voice_retry, Toast.LENGTH_SHORT).show();
            }
        });
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        ui.postDelayed(voiceTimeout, 20_000);
        try { session.startListening(speech); }
        catch (SecurityException | IllegalArgumentException error) {
            finishVoice();
            Toast.makeText(this, R.string.search_voice_permission, Toast.LENGTH_LONG).show();
        }
    }

    private void updateVoiceButton() {
        int color = voicePending ? (microphone.isFocused() ? 0xFFC62828 : 0xFFFF8A80)
                : microphone.isFocused() ? Color.BLACK : Color.WHITE;
        microphone.setImageTintList(android.content.res.ColorStateList.valueOf(color));
        microphone.setContentDescription(getString(voicePending ? R.string.search_voice_cancel : R.string.search_voice));
        microphone.setTooltipText(getString(voicePending ? R.string.search_voice_cancel : R.string.search_voice));
    }

    private void finishVoice() {
        voicePending = false;
        ui.removeCallbacks(voiceTimeout);
        SpeechRecognizer previous = recognizer;
        recognizer = null;
        if (previous != null) { previous.cancel(); previous.destroy(); }
        if (microphone != null) updateVoiceButton();
        if (input != null) input.setHint(R.string.search_movies);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != VOICE_PERMISSION) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startVoiceInput();
        else Toast.makeText(this, R.string.search_voice_permission, Toast.LENGTH_LONG).show();
    }

    @Override public void onBackPressed() {
        if (voicePending) { finishVoice(); resumeTypedSearch(); }
        else super.onBackPressed();
    }

    @Override protected void onPause() {
        finishVoice();
        super.onPause();
    }

    private void resumeTypedSearch() {
        String query = input.getText().toString().trim();
        if (!query.isEmpty() && !query.equals(currentQuery)) ui.postDelayed(debounce, 650);
    }

    @Override public boolean onSearchRequested() {
        startVoiceInput();
        return true;
    }

    private void search(boolean committed) {
        String query = input.getText().toString().trim();
        if (committed) {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
        focusWhenLoaded = committed;
        if (query.equals(currentQuery)) {
            if (committed && firstCard != null) firstCard.requestFocus();
            return;
        }
        currentQuery = query;
        int request = ++generation;
        clearQueue(network); clearQueue(providers); clearQueue(images);
        content.removeAllViews(); firstCard = null;
        status.setVisibility(View.GONE);
        if (query.isEmpty()) { loading.setVisibility(View.INVISIBLE); return; }
        if (BuildConfig.TMDB_TOKEN.isEmpty()) { message(R.string.search_credentials_error); return; }
        loading.setVisibility(View.VISIBLE);
        network.execute(() -> {
            if (!active(request)) return;
            try {
                List<MovieCatalog.Title> titles = MovieCatalog.search(query);
                ui.post(() -> { if (active(request)) showResults(titles, request); });
            } catch (Exception error) {
                ui.post(() -> {
                    if (!active(request)) return;
                    currentQuery = ""; // Submitting the same query again retries a failed request.
                    message(R.string.search_short_error);
                });
            }
        });
    }

    private void showResults(List<MovieCatalog.Title> titles, int request) {
        loading.setVisibility(View.INVISIBLE);
        content.removeAllViews(); scroll.scrollTo(0, 0);
        if (titles.isEmpty()) { message(R.string.search_short_empty); return; }
        LinearLayout row = null;
        for (int i = 0; i < titles.size(); i++) {
            MovieCatalog.Title title = titles.get(i);
            if (i % 5 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBaselineAligned(false);
                row.setGravity(Gravity.TOP);
                row.setClipChildren(false);
                content.addView(row);
            }
            LinearLayout card = column();
            card.setId(View.generateViewId());
            card.setClipChildren(false);
            card.setFocusable(true); card.setFocusableInTouchMode(true); card.setClickable(true);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(0, dp(292), 1);
            cardParams.setMargins(dp(4), dp(4), dp(4), dp(14));
            row.addView(card, cardParams);
            FrameLayout artwork = new FrameLayout(this);
            artwork.setClipChildren(false);
            card.addView(artwork, new LinearLayout.LayoutParams(-1, dp(224)));
            ImageView poster = new ImageView(this);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(0xFF171717); shape.setCornerRadius(dp(12));
            poster.setBackground(shape); poster.setClipToOutline(true);
            FrameLayout.LayoutParams posterParams = new FrameLayout.LayoutParams(-1, -1);
            posterParams.setMargins(dp(6), dp(6), dp(6), dp(6));
            artwork.addView(poster, posterParams);
            GlassView glass = new GlassView(this, null);
            glass.setRadius(dp(12)); glass.setAlpha(0f);
            glass.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            artwork.addView(glass, new FrameLayout.LayoutParams(-1, -1));
            TextView name = text(title.name, 17, 0xFFF2F2F2);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(dp(6), dp(6), dp(6), 0);
            card.addView(name);
            TextView platforms = text("…", 13, 0xFFB8B8B8);
            platforms.setMaxLines(2);
            platforms.setEllipsize(android.text.TextUtils.TruncateAt.END);
            platforms.setPadding(dp(6), dp(3), dp(6), 0);
            card.addView(platforms);
            if (i < 5) card.setNextFocusUpId(input.getId());
            card.setOnFocusChangeListener((v, focused) -> {
                glass.animate().alpha(focused ? 1f : 0f).setDuration(160).start();
                artwork.animate().scaleX(focused ? 1.035f : 1f).scaleY(focused ? 1.035f : 1f).setDuration(180).start();
                if (focused) card.requestRectangleOnScreen(new android.graphics.Rect(0, -dp(6), card.getWidth(), card.getHeight()), false);
            });
            card.setContentDescription(title.name + (title.year.isEmpty() ? "" : ", " + title.year));
            List<MovieCatalog.Service> available = new ArrayList<>();
            final boolean[] ready = {false};
            card.setOnClickListener(v -> {
                if (!ready[0]) {
                    Toast.makeText(this, R.string.search_checking_short, Toast.LENGTH_SHORT).show();
                    return;
                }
                for (MovieCatalog.Service service : available) {
                    Intent launch = getPackageManager().getLeanbackLaunchIntentForPackage(service.pkg);
                    if (launch == null) launch = getPackageManager().getLaunchIntentForPackage(service.pkg);
                    if (launch == null) continue;
                    try { startActivity(launch); return; }
                    catch (ActivityNotFoundException | SecurityException ignored) {}
                }
                Toast.makeText(this, R.string.search_no_app, Toast.LENGTH_SHORT).show();
            });
            providers.execute(() -> {
                if (!active(request)) return;
                try {
                    List<MovieCatalog.Offer> offers = MovieCatalog.offers(title);
                    ui.post(() -> {
                        if (!active(request)) return;
                        ready[0] = true;
                        List<String> labels = new ArrayList<>();
                        // Stable preference: Netflix, Prime, JioHotstar, SonyLIV, MX Player, FanCode.
                        for (MovieCatalog.Service service : MovieCatalog.Service.values()) {
                            for (MovieCatalog.Offer offer : offers) if (offer.service == service) {
                                available.add(service);
                                String label = service.label;
                                if ("rent".equals(offer.kind)) label += " · " + getString(R.string.search_rent);
                                else if ("buy".equals(offer.kind)) label += " · " + getString(R.string.search_buy);
                                labels.add(label);
                            }
                        }
                        String label = labels.isEmpty() ? getString(R.string.search_not_listed) : android.text.TextUtils.join(" · ", labels);
                        platforms.setText(label);
                        card.setContentDescription(title.name + (title.year.isEmpty() ? "" : ", " + title.year) + ", " + label);
                    });
                } catch (Exception error) {
                    ui.post(() -> {
                        if (!active(request)) return;
                        platforms.setText(R.string.search_availability_error);
                        card.setOnClickListener(v -> Toast.makeText(this,
                                R.string.search_availability_error, Toast.LENGTH_SHORT).show());
                    });
                }
            });
            if (!title.poster.isEmpty() && !"null".equals(title.poster)) loadPoster(poster, title.poster, request);
            if (firstCard == null) {
                firstCard = card;
                input.setNextFocusDownId(card.getId());
                microphone.setNextFocusDownId(card.getId());
            }
        }
        int blanks = (5 - titles.size() % 5) % 5;
        for (int i = 0; i < blanks; i++) {
            View blank = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, 1, 1);
            params.setMargins(dp(4), 0, dp(4), 0); row.addView(blank, params);
        }
        if (focusWhenLoaded && firstCard != null) firstCard.requestFocus();
    }

    private void message(int resource) {
        loading.setVisibility(View.INVISIBLE);
        status.setText(resource); status.setVisibility(View.VISIBLE);
    }
    private void clearQueue(ExecutorService executor) {
        if (executor instanceof ThreadPoolExecutor) ((ThreadPoolExecutor) executor).getQueue().clear();
    }
    private boolean active(int request) { return !isDestroyed() && !isFinishing() && request == generation; }

    private void loadPoster(ImageView view, String path, int request) {
        images.execute(() -> {
            if (!active(request)) return;
            HttpURLConnection connection = null;
            try {
                if (!path.matches("/[A-Za-z0-9._-]+")) return;
                connection = (HttpURLConnection) new URL("https://image.tmdb.org/t/p/w185" + path).openConnection();
                connection.setConnectTimeout(6000); connection.setReadTimeout(6000);
                try (java.io.InputStream in = connection.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(in);
                    ui.post(() -> { if (active(request)) view.setImageBitmap(bitmap); });
                }
            } catch (Exception error) {
                android.util.Log.w("TvMovieSearch", "Poster download failed: " + error.getClass().getSimpleName());
            } finally { if (connection != null) connection.disconnect(); }
        });
    }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view;
    }
    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size);
        view.setTextColor(color); view.setTypeface(font); view.setFontVariationSettings("'wght' 450"); return view;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onSaveInstanceState(Bundle state) {
        state.putString("query", input.getText().toString()); super.onSaveInstanceState(state);
    }
    @Override public void onDestroy() {
        finishVoice();
        generation++; network.shutdownNow(); providers.shutdownNow(); images.shutdownNow();
        ui.removeCallbacksAndMessages(null); super.onDestroy();
    }
}
