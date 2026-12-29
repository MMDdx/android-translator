package com.example.lingoflow;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main screen of LingoFlow.
 * Uses:
 *  - ConstraintLayout (inside NestedScrollView) for responsive UI design
 *  - Spinner + ArrayAdapter.createFromResource + OnItemSelectedListener
 *  - SharedPreferences + AlertDialog to save/clear history and selected languages
 *  - RecyclerView + custom HistoryAdapter
 *  - XML Animations (res/anim) with AnimationUtils.loadAnimation
 */
public class MainActivity extends AppCompatActivity
        implements AdapterView.OnItemSelectedListener, TextToSpeech.OnInitListener {

    private static final String PREFS_NAME = "lingoflow_prefs";
    private static final String KEY_HISTORY = "history_json";
    private static final String KEY_SOURCE_POS = "source_pos";
    private static final String KEY_TARGET_POS = "target_pos";
    private static final int MAX_HISTORY = 25;
    private static final int MAX_BYTES = 500;

    // UI Views
    private Spinner spSourceLang, spTargetLang;
    private ImageButton btnSwap;
    private EditText etSourceText;
    private TextView tvCharCount, tvResultLang, tvTranslatedText;
    private MaterialButton btnTranslate;
    private ProgressBar progressTranslate;
    private LinearLayout cardResult, sectionHistory;
    private RecyclerView rvHistory;

    // Language data loaded from res/values/strings.xml
    private String[] languageNames;
    private String[] languageCodes;

    // History list + adapter + storage
    private SharedPreferences pref;
    private final List<HistoryItem> historyList = new ArrayList<>();
    private HistoryAdapter historyAdapter;

    // API helper & Text-to-Speech
    private MyMemoryTranslator translator;
    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        applySystemBarInsets();

        pref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        translator = new MyMemoryTranslator();
        textToSpeech = new TextToSpeech(this, this);

        // Load language arrays from strings.xml
        languageNames = getResources().getStringArray(R.array.language_names);
        languageCodes = getResources().getStringArray(R.array.language_codes);

        initViews();
        setupSpinners();
        setupHistoryRecyclerView();
        setupClickListeners();
        loadSavedHistory();
    }

    // Keeps content clear of the status bar and navigation bar on modern Android versions
    private void applySystemBarInsets() {
        View root = findViewById(R.id.mainRoot);
        final int padStart = root.getPaddingStart();
        final int padTop = root.getPaddingTop();
        final int padEnd = root.getPaddingEnd();
        final int padBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPaddingRelative(
                    padStart + bars.left,
                    padTop + bars.top,
                    padEnd + bars.right,
                    padBottom + bars.bottom
            );
            return insets;
        });
    }

    private void initViews() {
        spSourceLang = findViewById(R.id.spSourceLang);
        spTargetLang = findViewById(R.id.spTargetLang);
        btnSwap = findViewById(R.id.btnSwap);
        etSourceText = findViewById(R.id.etSourceText);
        tvCharCount = findViewById(R.id.tvCharCount);
        btnTranslate = findViewById(R.id.btnTranslate);
        progressTranslate = findViewById(R.id.progressTranslate);
        cardResult = findViewById(R.id.cardResult);
        tvResultLang = findViewById(R.id.tvResultLang);
        tvTranslatedText = findViewById(R.id.tvTranslatedText);
        sectionHistory = findViewById(R.id.sectionHistory);
        rvHistory = findViewById(R.id.rvHistory);
    }

    // Sets up both Spinners using ArrayAdapter.createFromResource (from Spinner lesson)
    private void setupSpinners() {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.language_names,
                R.layout.item_spinner_language
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);

        spSourceLang.setAdapter(adapter);
        spTargetLang.setAdapter(adapter);

        spSourceLang.setOnItemSelectedListener(this);
        spTargetLang.setOnItemSelectedListener(this);

        // Restore last saved language choices (default: English -> Spanish)
        int savedSource = pref.getInt(KEY_SOURCE_POS, 0);
        int savedTarget = pref.getInt(KEY_TARGET_POS, 2);
        spSourceLang.setSelection(safeIndex(savedSource));
        spTargetLang.setSelection(safeIndex(savedTarget));
    }

    // Called automatically whenever a user picks a language from either Spinner
    @Override
    public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
        SharedPreferences.Editor editor = pref.edit();
        if (parent.getId() == R.id.spSourceLang) {
            editor.putInt(KEY_SOURCE_POS, position);
        } else if (parent.getId() == R.id.spTargetLang) {
            editor.putInt(KEY_TARGET_POS, position);
        }
        editor.apply();
    }

    @Override
    public void onNothingSelected(AdapterView<?> parent) {
        // Nothing needed here
    }

    // Sets up RecyclerView with LinearLayoutManager + HistoryAdapter
    private void setupHistoryRecyclerView() {
        historyAdapter = new HistoryAdapter(historyList, new HistoryAdapter.OnItemActionListener() {
            @Override
            public void onItemClick(HistoryItem item) {
                selectLanguageByCode(spSourceLang, item.getSourceLangCode());
                selectLanguageByCode(spTargetLang, item.getTargetLangCode());
                etSourceText.setText(item.getSourceText());
                etSourceText.setSelection(item.getSourceText().length());
                showResultCard(item.getTargetLangName(), item.getTranslatedText());
            }

            @Override
            public void onDeleteClick(int position) {
                if (position >= 0 && position < historyList.size()) {
                    historyList.remove(position);
                    historyAdapter.notifyDataSetChanged();
                    saveHistoryToPrefs();
                    updateHistoryVisibility();
                }
            }
        });

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        rvHistory.setNestedScrollingEnabled(false);
        rvHistory.setAdapter(historyAdapter);
    }

    private void setupClickListeners() {
        // Live byte counter (MyMemory allows up to 500 bytes per request)
        etSourceText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int byteLen = s.toString().getBytes(StandardCharsets.UTF_8).length;
                tvCharCount.setText(getString(R.string.byte_counter, byteLen, MAX_BYTES));
                int colorRes = (byteLen > MAX_BYTES) ? R.color.error_text : R.color.text_secondary;
                tvCharCount.setTextColor(ContextCompat.getColor(MainActivity.this, colorRes));
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnSwap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                swapLanguages();
            }
        });

        btnTranslate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performTranslation();
            }
        });

        findViewById(R.id.btnClearSource).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etSourceText.setText("");
                cardResult.setVisibility(View.GONE);
            }
        });

        findViewById(R.id.btnPasteSource).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pasteFromClipboard();
            }
        });

        findViewById(R.id.btnSpeakSource).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int pos = spSourceLang.getSelectedItemPosition();
                speakText(etSourceText.getText().toString().trim(), languageCodes[pos]);
            }
        });

        findViewById(R.id.btnCopyResult).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyToClipboard(tvTranslatedText.getText().toString().trim());
            }
        });

        findViewById(R.id.btnShareResult).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareText(tvTranslatedText.getText().toString().trim());
            }
        });

        findViewById(R.id.btnSpeakResult).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int pos = spTargetLang.getSelectedItemPosition();
                speakText(tvTranslatedText.getText().toString().trim(), languageCodes[pos]);
            }
        });

        // Uses AlertDialog confirmation before clearing SharedPreferences history
        findViewById(R.id.btnClearHistory).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClearHistory();
            }
        });
    }

    // Plays XML rotate animation (res/anim/rotate_swap.xml) and swaps both languages
    private void swapLanguages() {
        Animation rotateAnim = AnimationUtils.loadAnimation(getApplicationContext(), R.anim.rotate_swap);
        btnSwap.startAnimation(rotateAnim);

        int sourcePos = spSourceLang.getSelectedItemPosition();
        int targetPos = spTargetLang.getSelectedItemPosition();
        spSourceLang.setSelection(targetPos);
        spTargetLang.setSelection(sourcePos);

        if (cardResult.getVisibility() == View.VISIBLE) {
            String previousResult = tvTranslatedText.getText().toString().trim();
            if (!previousResult.isEmpty()) {
                etSourceText.setText(previousResult);
                etSourceText.setSelection(previousResult.length());
            }
        }
    }

    private void performTranslation() {
        String text = etSourceText.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.enter_text_prompt, Toast.LENGTH_SHORT).show();
            return;
        }

        int byteLen = text.getBytes(StandardCharsets.UTF_8).length;
        if (byteLen > MAX_BYTES) {
            Toast.makeText(this, R.string.text_too_long, Toast.LENGTH_SHORT).show();
            return;
        }

        int srcPos = spSourceLang.getSelectedItemPosition();
        int tgtPos = spTargetLang.getSelectedItemPosition();
        String srcCode = languageCodes[srcPos];
        String srcName = languageNames[srcPos];
        String tgtCode = languageCodes[tgtPos];
        String tgtName = languageNames[tgtPos];

        if (srcCode.equals(tgtCode)) {
            showResultCard(tgtName, text);
            return;
        }

        setLoading(true);
        translator.translate(text, srcCode, tgtCode, new MyMemoryTranslator.Callback() {
            @Override
            public void onSuccess(String translatedText) {
                setLoading(false);
                showResultCard(tgtName, translatedText);
                addHistoryItem(new HistoryItem(srcCode, srcName, tgtCode, tgtName, text, translatedText));
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        btnTranslate.setEnabled(!loading);
        btnTranslate.setText(loading ? R.string.translating : R.string.translate);
        progressTranslate.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    // Plays XML fade animation (res/anim/fade_in_result.xml) when showing the result card
    private void showResultCard(String targetLangName, String translatedText) {
        tvResultLang.setText(targetLangName);
        tvTranslatedText.setText(translatedText);

        boolean wasHidden = (cardResult.getVisibility() != View.VISIBLE);
        cardResult.setVisibility(View.VISIBLE);
        if (wasHidden) {
            Animation fadeIn = AnimationUtils.loadAnimation(getApplicationContext(), R.anim.fade_in_result);
            cardResult.startAnimation(fadeIn);
        }
    }

    private void confirmClearHistory() {
        new AlertDialog.Builder(MainActivity.this)
                .setTitle(R.string.confirm_clear_title)
                .setMessage(R.string.confirm_clear_message)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    historyList.clear();
                    historyAdapter.notifyDataSetChanged();
                    SharedPreferences.Editor editor = pref.edit();
                    editor.remove(KEY_HISTORY);
                    editor.apply();
                    updateHistoryVisibility();
                    Toast.makeText(MainActivity.this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void addHistoryItem(HistoryItem newItem) {
        // Remove duplicate entry if it already exists
        for (int i = 0; i < historyList.size(); i++) {
            HistoryItem existing = historyList.get(i);
            if (existing.getSourceLangCode().equals(newItem.getSourceLangCode())
                    && existing.getTargetLangCode().equals(newItem.getTargetLangCode())
                    && existing.getSourceText().equalsIgnoreCase(newItem.getSourceText())) {
                historyList.remove(i);
                break;
            }
        }
        historyList.add(0, newItem);
        if (historyList.size() > MAX_HISTORY) {
            historyList.remove(historyList.size() - 1);
        }
        historyAdapter.notifyDataSetChanged();
        saveHistoryToPrefs();
        updateHistoryVisibility();
    }

    private void saveHistoryToPrefs() {
        JSONArray array = new JSONArray();
        try {
            for (HistoryItem item : historyList) {
                JSONObject obj = new JSONObject();
                obj.put("srcCode", item.getSourceLangCode());
                obj.put("srcName", item.getSourceLangName());
                obj.put("tgtCode", item.getTargetLangCode());
                obj.put("tgtName", item.getTargetLangName());
                obj.put("srcText", item.getSourceText());
                obj.put("tgtText", item.getTranslatedText());
                array.put(obj);
            }
        } catch (Exception ignored) {
        }
        SharedPreferences.Editor editor = pref.edit();
        editor.putString(KEY_HISTORY, array.toString());
        editor.apply();
    }

    private void loadSavedHistory() {
        historyList.clear();
        String savedJson = pref.getString(KEY_HISTORY, "[]");
        try {
            JSONArray array = new JSONArray(savedJson);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                historyList.add(new HistoryItem(
                        obj.optString("srcCode", "en"),
                        obj.optString("srcName", "English"),
                        obj.optString("tgtCode", "es"),
                        obj.optString("tgtName", "Spanish"),
                        obj.optString("srcText", ""),
                        obj.optString("tgtText", "")
                ));
            }
        } catch (Exception ignored) {
        }
        historyAdapter.notifyDataSetChanged();
        updateHistoryVisibility();
    }

    private void updateHistoryVisibility() {
        sectionHistory.setVisibility(historyList.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void selectLanguageByCode(Spinner spinner, String code) {
        for (int i = 0; i < languageCodes.length; i++) {
            if (languageCodes[i].equalsIgnoreCase(code)) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private int safeIndex(int index) {
        if (index >= 0 && index < languageNames.length) {
            return index;
        }
        return 0;
    }

    private void pasteFromClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip() != null) {
            ClipData.Item item = clipboard.getPrimaryClip().getItemAt(0);
            if (item != null && item.getText() != null) {
                String pasted = item.getText().toString();
                etSourceText.setText(pasted);
                etSourceText.setSelection(pasted.length());
                return;
            }
        }
        Toast.makeText(this, R.string.clipboard_empty, Toast.LENGTH_SHORT).show();
    }

    private void copyToClipboard(String text) {
        if (text.isEmpty()) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Translation", text));
            Toast.makeText(this, R.string.copied_toast, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareText(String text) {
        if (text.isEmpty()) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, getString(R.string.share_via)));
    }

    private void speakText(String text, String langCode) {
        if (text.isEmpty()) {
            return;
        }
        if (!ttsReady) {
            Toast.makeText(this, R.string.tts_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        Locale locale = Locale.forLanguageTag(langCode);
        int result = textToSpeech.setLanguage(locale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(this, R.string.tts_lang_not_supported, Toast.LENGTH_SHORT).show();
            return;
        }
        textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lingoflow_tts");
    }

    @Override
    public void onInit(int status) {
        ttsReady = (status == TextToSpeech.SUCCESS);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (translator != null) {
            translator.shutdown();
        }
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
    }
}
