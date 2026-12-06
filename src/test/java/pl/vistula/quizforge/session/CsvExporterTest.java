package pl.vistula.quizforge.session;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CsvExporterTest {

    @Test
    void quotesAndEscapes() {
        assertEquals("\"Anna \"\"Ania\"\" K.\"", CsvExporter.cell("Anna \"Ania\" K."));
    }

    @Test
    void blocksFormulaInjection() {
        assertEquals("\"'=HYPERLINK(1)\"", CsvExporter.cell("=HYPERLINK(1)"));
        assertEquals("\"'@cmd\"", CsvExporter.cell("@cmd"));
    }

    @Test
    void keepsNegativeNumbers() {
        assertEquals("\"-5\"", CsvExporter.cell("-5"));
    }
}
