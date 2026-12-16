import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.DeflaterOutputStream;
import javax.swing.table.TableModel;

public final class TransactionPdfReport {
    // A4 portrait in PDF points. Render at twice the page dimensions for legible print.
    private static final int WIDTH = 595;
    private static final int HEIGHT = 842;
    private static final int SCALE = 2;
    private static final int MARGIN = 24;
    private static final int TABLE_WIDTH = WIDTH - 2 * MARGIN;
    private static final int TABLE_TOP = 118;
    private static final int HEADER_HEIGHT = 24;
    private static final int TABLE_BOTTOM = HEIGHT - 36;
    private static final int LINE_HEIGHT = 15;
    private static final int CELL_PADDING = 4;
    private static final int[] COLUMN_WIDTHS = {100, 90, 96, 60, 108, 93};
    private static final String[] HEADERS = {"DATE", "REFERENCE", "ITEM", "QTY", "FROM/TO", "PROCESSED BY"};

    private static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
    private static final Font HEADING = BODY.deriveFont(12f);
    private static final Color HEADER_GREEN = new Color(169, 209, 142);

    private TransactionPdfReport() {
    }

    public static void save(Path destination, boolean replace, String type, String period,
                            String campusName, TableModel transactions) throws IOException {
        if (transactions.getColumnCount() != COLUMN_WIDTHS.length) {
            throw new IllegalArgumentException("A transaction report requires six columns.");
        }

        Path target = destination.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), ".transaction-report-", ".pdf");
        try {
            try (RandomAccessFile output = new RandomAccessFile(temporary.toFile(), "rw")) {
                Pdf pdf = new Pdf(output);
                writePages(pdf, type, period, campusName, transactions);
                pdf.finish();
            }

            if (replace) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temporary, target);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void writePages(Pdf pdf, String type, String period, String campusName,
                                   TableModel transactions) throws IOException {
        int row = 0;
        int rowLine = 0;
        List<List<TextLayout>> cells = null;
        do {
            BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE,
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.scale(SCALE, SCALE);
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                drawPage(graphics, type, period, campusName);

                int y = TABLE_TOP + HEADER_HEIGHT;
                if (transactions.getRowCount() == 0) {
                    int rowHeight = 2 * CELL_PADDING + LINE_HEIGHT;
                    drawGrid(graphics, y, rowHeight);
                    drawGrid(graphics, y + rowHeight, rowHeight);
                }

                while (row < transactions.getRowCount()) {
                    if (cells == null) {
                        cells = new ArrayList<>();
                        for (int column = 0; column < COLUMN_WIDTHS.length; column++) {
                            Object value = transactions.getValueAt(row, column);
                            String text = value == null ? "" : value.toString();
                            cells.add(wrap(graphics, text, COLUMN_WIDTHS[column] - 2 * CELL_PADDING));
                        }
                    }

                    int remaining = (TABLE_BOTTOM - y - 2 * CELL_PADDING) / LINE_HEIGHT;
                    int linesLeft = cells.stream().mapToInt(List::size).max().orElse(1) - rowLine;
                    if (remaining < 1 || (linesLeft > remaining && rowLine == 0 && y > TABLE_TOP + HEADER_HEIGHT)) {
                        break;
                    }

                    int lines = Math.min(remaining, linesLeft);
                    int rowHeight = 2 * CELL_PADDING + lines * LINE_HEIGHT;
                    drawRow(graphics, cells, rowLine, lines, y, rowHeight);
                    y += rowHeight;
                    rowLine += lines;
                    if (lines == linesLeft) {
                        row++;
                        rowLine = 0;
                        cells = null;
                    }
                }
            } finally {
                graphics.dispose();
            }
            pdf.addPage(image);
        } while (row < transactions.getRowCount());
    }

    private static void drawPage(Graphics2D graphics, String type, String period, String campusName) {
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, WIDTH, HEIGHT);
        graphics.setColor(Color.BLACK);
        graphics.setFont(HEADING);
        graphics.setStroke(new BasicStroke(0.65f));

        String title = campusName.toUpperCase(Locale.ROOT) + " Transaction Report";
        drawCentered(graphics, title, 0, WIDTH, 48);
        String subtitle = type + " report for "
                + (period == null ? "all months" : "the month of " + period) + ":";
        graphics.drawString(subtitle, MARGIN + 12, 104);

        graphics.setColor(HEADER_GREEN);
        graphics.fillRect(MARGIN, TABLE_TOP, TABLE_WIDTH, HEADER_HEIGHT);
        graphics.setColor(Color.BLACK);
        drawGrid(graphics, TABLE_TOP, HEADER_HEIGHT);
        graphics.setFont(HEADING.deriveFont(11f));
        int x = MARGIN;
        for (int column = 0; column < COLUMN_WIDTHS.length; column++) {
            drawCentered(graphics, HEADERS[column], x, COLUMN_WIDTHS[column], TABLE_TOP + 15);
            x += COLUMN_WIDTHS[column];
        }

        graphics.setFont(BODY);
    }

    private static void drawCentered(Graphics2D graphics, String text, int left, int width, int baseline) {
        int textWidth = graphics.getFontMetrics().stringWidth(text);
        graphics.drawString(text, left + (width - textWidth) / 2, baseline);
    }

    private static void drawGrid(Graphics2D graphics, int y, int height) {
        graphics.drawRect(MARGIN, y, TABLE_WIDTH, height);
        int x = MARGIN;
        for (int column = 0; column < COLUMN_WIDTHS.length - 1; column++) {
            x += COLUMN_WIDTHS[column];
            graphics.drawLine(x, y, x, y + height);
        }
    }

    private static List<TextLayout> wrap(Graphics2D graphics, String text, int width) {
        List<TextLayout> lines = new ArrayList<>();
        for (String paragraph : text.split("\\R", -1)) {
            AttributedString content = new AttributedString(paragraph.isEmpty() ? " " : paragraph);
            content.addAttribute(TextAttribute.FONT, BODY);
            LineBreakMeasurer measurer = new LineBreakMeasurer(content.getIterator(),
                    graphics.getFontRenderContext());
            while (measurer.getPosition() < Math.max(1, paragraph.length())) {
                lines.add(measurer.nextLayout(width));
            }
        }
        return lines;
    }

    private static void drawRow(Graphics2D graphics, List<List<TextLayout>> cells,
                                int firstLine, int lines, int y, int height) {
        drawGrid(graphics, y, height);
        int x = MARGIN;
        for (int column = 0; column < COLUMN_WIDTHS.length; column++) {
            List<TextLayout> columnLines = cells.get(column);
            for (int line = 0; line < lines && firstLine + line < columnLines.size(); line++) {
                TextLayout layout = columnLines.get(firstLine + line);
                float left = column == 3
                        ? x + COLUMN_WIDTHS[column] - CELL_PADDING - layout.getAdvance()
                        : x + CELL_PADDING;
                layout.draw(graphics, left, y + CELL_PADDING + 11 + line * LINE_HEIGHT);
            }
            x += COLUMN_WIDTHS[column];
        }
    }

    private static final class Pdf {
        private final RandomAccessFile output;
        private final List<Long> offsets = new ArrayList<>();
        private final List<String> pages = new ArrayList<>();

        private Pdf(RandomAccessFile output) throws IOException {
            this.output = output;
            // Reserve identifiers 1 and 2 for the catalog and page tree.
            offsets.add(0L);
            offsets.add(0L);
            offsets.add(0L);
            output.writeBytes("%PDF-1.4\n");
        }

        private void addPage(BufferedImage image) throws IOException {
            int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            int width = image.getWidth();
            byte[] scanline = new byte[width * 3];
            ByteArrayOutputStream compressed = new ByteArrayOutputStream();
            try (DeflaterOutputStream deflater = new DeflaterOutputStream(compressed)) {
                for (int row = 0; row < image.getHeight(); row++) {
                    for (int column = 0; column < width; column++) {
                        int pixel = pixels[row * width + column];
                        int channel = column * 3;
                        scanline[channel] = (byte) (pixel >> 16);
                        scanline[channel + 1] = (byte) (pixel >> 8);
                        scanline[channel + 2] = (byte) pixel;
                    }
                    deflater.write(scanline);
                }
            }
            int imageId = offsets.size();
            stream(" /Type /XObject /Subtype /Image /Width " + image.getWidth()
                    + " /Height " + image.getHeight()
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode",
                    compressed.toByteArray());
            int drawingId = offsets.size();
            stream("", ("q\n" + WIDTH + " 0 0 " + HEIGHT + " 0 0 cm\n/ReportPage Do\nQ\n")
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));

            int pageId = offsets.size();
            object(pageId, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + WIDTH + " " + HEIGHT
                    + "] /Resources << /XObject << /ReportPage " + imageId + " 0 R >> >>"
                    + " /Contents " + drawingId + " 0 R >>");
            pages.add(pageId + " 0 R");
        }

        private void stream(String dictionary, byte[] data) throws IOException {
            beginObject(offsets.size());
            output.writeBytes("<< /Length " + data.length + dictionary + " >>\nstream\n");
            output.write(data);
            output.writeBytes("\nendstream\nendobj\n");
        }

        private void object(int id, String contents) throws IOException {
            beginObject(id);
            output.writeBytes(contents + "\nendobj\n");
        }

        private void beginObject(int id) throws IOException {
            long offset = output.getFilePointer();
            if (id == offsets.size()) {
                offsets.add(offset);
            } else {
                offsets.set(id, offset);
            }
            output.writeBytes(id + " 0 obj\n");
        }

        private void finish() throws IOException {
            object(1, "<< /Type /Catalog /Pages 2 0 R >>");
            object(2, "<< /Type /Pages /Count " + pages.size()
                    + " /Kids [" + String.join(" ", pages) + "] >>");

            long xref = output.getFilePointer();
            output.writeBytes("xref\n0 " + offsets.size() + "\n0000000000 65535 f \n");
            for (int id = 1; id < offsets.size(); id++) {
                output.writeBytes(String.format(Locale.ROOT, "%010d 00000 n \n", offsets.get(id)));
            }
            output.writeBytes("trailer\n<< /Size " + offsets.size() + " /Root 1 0 R >>\n"
                    + "startxref\n" + xref + "\n%%EOF\n");
        }
    }
}
