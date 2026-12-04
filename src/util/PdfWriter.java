package src.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A tiny PDF writer (plain Java, no libraries). It writes text and lines using
 * the four standard PDF fonts, which is all the reports and receipts need.
 * Text is limited to Latin-1; other characters become "?".
 */
public class PdfWriter {

    public static final String HELVETICA = "F1";
    public static final String HELVETICA_BOLD = "F2";
    public static final String COURIER = "F3";
    public static final String COURIER_BOLD = "F4";

    public final float width;
    public final float height;

    private final List<StringBuilder> pages = new ArrayList<>();
    private StringBuilder current;

    public PdfWriter(float width, float height) {
        this.width = width;
        this.height = height;
        newPage();
    }

    public int pageCount() {
        return pages.size();
    }

    public void newPage() {
        current = new StringBuilder();
        pages.add(current);
    }

    /** Draws text with its baseline at (x, y); y is measured from the TOP of the page. */
    public void text(String font, float size, float x, float y, String text) {
        text(font, size, x, y, text, 0f);
    }

    public void text(String font, float size, float x, float y, String text, float gray) {
        current.append(String.format(Locale.US, "BT %.2f g /%s %.2f Tf %.2f %.2f Td (%s) Tj ET\n",
                gray, font, size, x, height - y, escape(text)));
    }

    public void textOnPage(int page, String font, float size, float x, float y, String text, float gray) {
        StringBuilder keep = current;
        current = pages.get(page);
        text(font, size, x, y, text, gray);
        current = keep;
    }

    public void line(float x1, float y1, float x2, float y2, float lineWidth, float gray) {
        current.append(String.format(Locale.US, "%.2f G %.2f w %.2f %.2f m %.2f %.2f l S\n",
                gray, lineWidth, x1, height - y1, x2, height - y2));
    }

    public void fillRect(float x, float y, float w, float h, float gray) {
        current.append(String.format(Locale.US, "%.2f g %.2f %.2f %.2f %.2f re f\n", gray, x, height - y - h, w, h));
    }

    private static String escape(String text) {

        StringBuilder sb = new StringBuilder();

        for (char c : text == null ? "".toCharArray() : text.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < 32) {
                sb.append(' ');
            } else if (c > 255) {
                sb.append('?');
            } else if (c > 126) {
                sb.append(String.format("\\%03o", (int) c));
            } else {
                sb.append(c);
            }
        }

        return sb.toString();
    }

    public void save(File file) throws IOException {
        try (OutputStream out = Files.newOutputStream(file.toPath())) {
            out.write(toBytes());
        }
    }

    public byte[] toBytes() throws IOException {

        // object numbers: 1 catalog, 2 pages, 3-6 fonts, then (content, page) pairs
        List<byte[]> objects = new ArrayList<>();

        int firstPageObject = 7;
        StringBuilder kids = new StringBuilder();

        for (int i = 0; i < pages.size(); i++) {
            kids.append(firstPageObject + i * 2 + 1).append(" 0 R ");
        }

        objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        objects.add(ascii("<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Courier-Bold /Encoding /WinAnsiEncoding >>"));

        for (int i = 0; i < pages.size(); i++) {

            byte[] content = pages.get(i).toString().getBytes(StandardCharsets.ISO_8859_1);

            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            stream.write(ascii("<< /Length " + content.length + " >>\nstream\n"));
            stream.write(content);
            stream.write(ascii("\nendstream"));
            objects.add(stream.toByteArray());

            objects.add(ascii(String.format(Locale.US,
                    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Contents %d 0 R "
                            + "/Resources << /Font << /F1 3 0 R /F2 4 0 R /F3 5 0 R /F4 6 0 R >> >> >>",
                    width, height, firstPageObject + i * 2)));
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();

        out.write(ascii("%PDF-1.4\n"));

        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            out.write(ascii((i + 1) + " 0 obj\n"));
            out.write(objects.get(i));
            out.write(ascii("\nendobj\n"));
        }

        int xref = out.size();

        out.write(ascii("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n"));

        for (int offset : offsets) {
            out.write(ascii(String.format("%010d 00000 n \n", offset)));
        }

        out.write(ascii("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n"));

        return out.toByteArray();
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }
}
