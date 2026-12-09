package org.translatorBot;

/**
 * Поддерживаемые языки перевода: флаг, отображаемое название, ISO-код
 * и код языка для OCR.
 */
public enum Language {
    /** Русский язык. */
    RU("🇷🇺", "🇷🇺 Русский", "ru", "rus"),
    /** Английский язык. */
    EN("🇬🇧", "🇬🇧 Английский", "en", "eng"),
    /** Немецкий язык. */
    DE("🇩🇪", "🇩🇪 Немецкий", "de", "deu"),
    /** Французский язык. */
    FR("🇫🇷", "🇫🇷 Французский", "fr", "fra"),
    /** Испанский язык. */
    ES("🇪🇸", "🇪🇸 Испанский", "es", "spa");

    /** Флаг языка (используется в истории переводов). */
    public final String flag;
    /** Отображаемое название языка (с флагом). */
    public final String label;
    /** ISO-код языка (LibreTranslate и Whisper используют одни и те же коды). */
    public final String code;
    /** Код языка в Tesseract OCR. */
    public final String ocrCode;

    /**
     * @param flag    флаг языка
     * @param label   отображаемое название с флагом
     * @param code    ISO-код языка
     * @param ocrCode код языка в Tesseract OCR
     */
    Language(String flag, String label, String code, String ocrCode) {
        this.flag = flag;
        this.label = label;
        this.code = code;
        this.ocrCode = ocrCode;
    }
}
