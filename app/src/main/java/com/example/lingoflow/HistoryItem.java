package com.example.lingoflow;

/**
 * Simple model class representing one saved translation row in RecyclerView.
 */
public class HistoryItem {
    private final String sourceLangCode;
    private final String sourceLangName;
    private final String targetLangCode;
    private final String targetLangName;
    private final String sourceText;
    private final String translatedText;

    public HistoryItem(
            String sourceLangCode,
            String sourceLangName,
            String targetLangCode,
            String targetLangName,
            String sourceText,
            String translatedText
    ) {
        this.sourceLangCode = sourceLangCode;
        this.sourceLangName = sourceLangName;
        this.targetLangCode = targetLangCode;
        this.targetLangName = targetLangName;
        this.sourceText = sourceText;
        this.translatedText = translatedText;
    }

    public String getSourceLangCode() {
        return sourceLangCode;
    }

    public String getSourceLangName() {
        return sourceLangName;
    }

    public String getTargetLangCode() {
        return targetLangCode;
    }

    public String getTargetLangName() {
        return targetLangName;
    }

    public String getSourceText() {
        return sourceText;
    }

    public String getTranslatedText() {
        return translatedText;
    }
}
