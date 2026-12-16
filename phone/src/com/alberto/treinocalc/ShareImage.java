package com.alberto.treinocalc;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Imagem compartilhável de treino/recorde: PNG quadrado 1080×1080
 * (formato de feed/story), fundo escuro e verde do Treino,
 * desenhado com Canvas puro — sem AndroidX e sem FileProvider.
 *
 * Uso típico:
 *     Bitmap img = ShareImage.render("Novo recorde!", linhas);
 *     Uri uri = ShareImage.saveToGallery(context, img, "recorde.png");
 *     startActivity(ShareImage.shareIntent(context, uri));
 *
 * As linhas são texto livre em pt-BR montado por quem chama (ex.:
 * "Supino reto — 80 kg × 10", "Volume da semana: 12.450 kg").
 * Linha começando com "[x]" é destacada em verde/negrito.
 */
public class ShareImage {

    public static final int SIZE = 1080;

    // Mesma paleta do PhoneActivity.
    private static final int BG = 0xFF0A0E13;
    private static final int CARD = 0xFF18212D;
    private static final int BORDER = 0xFF2B3A4D;
    private static final int ACCENT = 0xFF22C55E;
    private static final int TEXT = 0xFFF2F6FA;
    private static final int MUTED = 0xFF9FB0C3;

    private static final float PAD = 84f;
    private static final int MAX_LINES = 12;

    private ShareImage() { }

    /** Renderiza título + linhas (null/vazio são tolerados). */
    public static Bitmap render(String title, List<String> lines) {
        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Fundo + cartão central.
        canvas.drawColor(BG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(CARD);
        RectF card = new RectF(48f, 48f, SIZE - 48f, SIZE - 48f);
        canvas.drawRoundRect(card, 48f, 48f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(BORDER);
        canvas.drawRoundRect(card, 48f, 48f, paint);
        paint.setStyle(Paint.Style.FILL);

        // Barra verde no topo do cartão.
        paint.setColor(ACCENT);
        canvas.drawRoundRect(new RectF(48f, 48f, SIZE - 48f, 64f),
                8f, 8f, paint);
        canvas.drawRect(48f, 56f, SIZE - 48f, 64f, paint);

        float maxWidth = SIZE - 2 * PAD;
        float y = 168f;

        // Marca pequena.
        paint.setColor(ACCENT);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(34f);
        paint.setLetterSpacing(0.18f);
        canvas.drawText("TREINO", PAD, y, paint);
        paint.setLetterSpacing(0f);
        y += 30f;

        // Título (quebra em até 2 linhas, encolhe se precisar).
        String safeTitle = title == null || title.trim().length() == 0
                ? "Meu treino" : title.trim();
        paint.setColor(TEXT);
        float titleSize = 76f;
        List<String> titleLines;
        while (true) {
            paint.setTextSize(titleSize);
            titleLines = wrap(paint, safeTitle, maxWidth);
            if (titleLines.size() <= 2 || titleSize <= 44f) break;
            titleSize -= 8f;
        }
        if (titleLines.size() > 2) {
            titleLines = new ArrayList<String>(titleLines.subList(0, 2));
            titleLines.set(1, ellipsize(paint, titleLines.get(1), maxWidth));
        }
        for (String line : titleLines) {
            y += titleSize * 1.08f;
            canvas.drawText(line, PAD, y, paint);
        }

        // Divisor verde.
        y += 44f;
        paint.setColor(ACCENT);
        canvas.drawRoundRect(new RectF(PAD, y, PAD + 120f, y + 10f),
                5f, 5f, paint);
        y += 58f;

        // Linhas do resumo: fonte encolhe conforme a quantidade para
        // caber entre o divisor e o rodapé.
        List<String> safeLines = new ArrayList<String>();
        if (lines != null) {
            for (String line : lines) {
                if (line != null && line.trim().length() > 0) {
                    safeLines.add(line.trim());
                }
            }
        }
        if (safeLines.size() > MAX_LINES) {
            safeLines = new ArrayList<String>(
                    safeLines.subList(0, MAX_LINES));
        }
        float footerY = SIZE - 128f;
        float available = footerY - 64f - y;
        float lineSize = 46f;
        if (!safeLines.isEmpty()) {
            float needed = safeLines.size() * lineSize * 1.45f;
            if (needed > available) {
                lineSize = Math.max(28f,
                        available / (safeLines.size() * 1.45f));
            }
        }
        for (String line : safeLines) {
            boolean highlight = line.startsWith("[x]");
            paint.setTypeface(highlight
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            paint.setColor(highlight ? ACCENT : TEXT);
            paint.setTextSize(fitSize(paint, line, maxWidth, lineSize));
            y += lineSize * 1.45f;
            canvas.drawText(line, PAD, y, paint);
        }

        // Rodapé.
        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(MUTED);
        paint.setTextSize(34f);
        canvas.drawText("Treino · Galaxy Watch 7", PAD, footerY, paint);

        return bmp;
    }

    /** Atalho com varargs: render("Recorde!", "Supino — 80 kg × 10"). */
    public static Bitmap render(String title, String... lines) {
        List<String> list = new ArrayList<String>();
        if (lines != null) {
            for (String line : lines) list.add(line);
        }
        return render(title, list);
    }

    /**
     * Salva o PNG na galeria via MediaStore e devolve a Uri
     * (content://), pronta para compartilhar sem FileProvider.
     *
     * API 29+: sem permissão nenhuma (RELATIVE_PATH Pictures/Treino
     * + IS_PENDING enquanto grava). API 26–28: o insert no MediaStore
     * pode exigir WRITE_EXTERNAL_STORAGE e lançar SecurityException se
     * a permissão não tiver sido concedida — quem chama decide se pede
     * a permissão ou mostra um aviso. Nome null/vazio gera um nome com
     * timestamp; ".png" é acrescentado se faltar.
     */
    public static Uri saveToGallery(Context context, Bitmap bitmap,
                                    String displayName) throws IOException {
        if (context == null || bitmap == null) {
            throw new IOException("contexto ou imagem ausente");
        }
        String name = displayName == null ? "" : displayName.trim();
        if (name.length() == 0) {
            name = "treino-calc-" + System.currentTimeMillis();
        }
        if (!name.toLowerCase(java.util.Locale.US).endsWith(".png")) {
            name = name + ".png";
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    "Pictures/Treino");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
        }

        ContentResolver resolver = context.getContentResolver();
        Uri uri = resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            throw new IOException("MediaStore recusou a imagem");
        }
        try {
            OutputStream out = resolver.openOutputStream(uri);
            if (out == null) {
                throw new IOException("sem saída para gravar a imagem");
            }
            try {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IOException("falha ao codificar PNG");
                }
                out.flush();
            } finally {
                out.close();
            }
        } catch (IOException e) {
            // Não deixa item quebrado/pendente na galeria.
            try {
                resolver.delete(uri, null, null);
            } catch (Exception ignored) { }
            throw e;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, done, null, null);
        }
        return uri;
    }

    /** Intent de compartilhamento (chooser) para a imagem salva. */
    public static Intent shareIntent(Context context, Uri uri) {
        return shareIntent(context, uri, null);
    }

    /** Idem, com texto opcional acompanhando a imagem. */
    public static Intent shareIntent(Context context, Uri uri, String text) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("image/png");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        if (text != null && text.trim().length() > 0) {
            send.putExtra(Intent.EXTRA_TEXT, text.trim());
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(send, "Compartilhar treino");
    }

    // ---------------- desenho: texto ----------------

    /** Maior tamanho (≤ base) em que a linha cabe na largura. */
    private static float fitSize(Paint paint, String line,
                                 float maxWidth, float baseSize) {
        float size = baseSize;
        paint.setTextSize(size);
        while (size > 24f && paint.measureText(line) > maxWidth) {
            size -= 2f;
            paint.setTextSize(size);
        }
        return size;
    }

    /** Quebra por palavras respeitando a largura máxima. */
    private static List<String> wrap(Paint paint, String text,
                                     float maxWidth) {
        List<String> out = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = current.length() == 0
                    ? word : current + " " + word;
            if (paint.measureText(candidate) <= maxWidth
                    || current.length() == 0) {
                current.setLength(0);
                current.append(candidate);
            } else {
                out.add(current.toString());
                current.setLength(0);
                current.append(word);
            }
        }
        if (current.length() > 0) out.add(current.toString());
        if (out.isEmpty()) out.add(text);
        return out;
    }

    private static String ellipsize(Paint paint, String line,
                                    float maxWidth) {
        String s = line;
        while (s.length() > 1 && paint.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
