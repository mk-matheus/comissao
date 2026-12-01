package com.mkmateus.api.relatorio;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.PdfTemplate;
import org.springframework.stereotype.Component;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import com.lowagie.text.pdf.ColumnText;

@Component
public class PdfExportador implements Exportador {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public void exportar(RelatorioDtos.Resultado resultado, OutputStream output) {
        try {
            boolean paisagem = resultado.colunas().size() > 6;
            Rectangle page = paisagem ? PageSize.A4.rotate() : PageSize.A4;
            Document document = new Document(page, 36, 36, 54, 42);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            writer.setPageEvent(new RodapeEvento());
            document.open();

            BaseFont base = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.EMBEDDED);
            Font tituloFont = new Font(base, 14, Font.BOLD);
            Font normalFont = new Font(base, 9);
            Font headerFont = new Font(base, 8, Font.BOLD);

            document.add(new Paragraph(resultado.titulo(), tituloFont));
            document.add(new Paragraph("Filtros: " + resultado.filtros(), normalFont));
            document.add(new Paragraph("Gerado em: "
                    + ZonedDateTime.ofInstant(resultado.geradoEm(), ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")), normalFont));

            PdfPTable table = new PdfPTable(resultado.colunas().size());
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.setSplitRows(true);
            for (RelatorioDtos.Coluna coluna : resultado.colunas()) {
                PdfPCell header = new PdfPCell(new Phrase(coluna.rotulo(), headerFont));
                header.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(header);
            }
            for (Map<String, Object> linha : resultado.linhas()) {
                for (RelatorioDtos.Coluna coluna : resultado.colunas()) {
                    table.addCell(new PdfPCell(new Phrase(pdfValor(linha.get(coluna.codigo()), coluna.tipo()),
                            normalFont)));
                }
            }
            if (!resultado.totais().isEmpty()) {
                for (RelatorioDtos.Coluna coluna : resultado.colunas()) {
                    Object valor = coluna == resultado.colunas().get(0)
                            ? "Total" : resultado.totais().get(coluna.codigo());
                    PdfPCell total = new PdfPCell(new Phrase(valor == null ? ""
                            : pdfValor(valor, coluna.tipo()), headerFont));
                    table.addCell(total);
                }
            }
            document.add(table);
            document.close();
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao gerar PDF", ex);
        }
    }

    private static String pdfValor(Object valor, RelatorioDtos.TipoColuna tipo) {
        if (valor == null) {
            return "";
        }
        if (tipo == RelatorioDtos.TipoColuna.DATA && valor instanceof LocalDate data) {
            return DATA.format(data);
        }
        if (tipo == RelatorioDtos.TipoColuna.MOEDA) {
            BigDecimal decimal = valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString().replace(',', '.'));
            decimal = decimal.setScale(2, RoundingMode.HALF_UP);
            return "R$ " + decimal.toPlainString().replace('.', ',');
        }
        return valor.toString();
    }

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public String extensao() {
        return "pdf";
    }

    private static class RodapeEvento extends PdfPageEventHelper {
        private PdfTemplate template;

        @Override
        public void onOpenDocument(com.lowagie.text.pdf.PdfWriter writer, Document document) {
            template = writer.getDirectContent().createTemplate(30, 16);
        }

        @Override
        public void onEndPage(com.lowagie.text.pdf.PdfWriter writer, Document document) {
            Phrase inicio = new Phrase("Página " + writer.getPageNumber() + " de ",
                    new Font(Font.HELVETICA, 8));
            float x = document.right() - 90;
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    inicio, document.right(), document.bottom() - 10, 0);
            writer.getDirectContent().addTemplate(template, x, document.bottom() - 11);
        }

        @Override
        public void onCloseDocument(com.lowagie.text.pdf.PdfWriter writer, Document document) {
            try {
                template.beginText();
                template.setFontAndSize(BaseFont.createFont(BaseFont.HELVETICA,
                        BaseFont.CP1252, BaseFont.NOT_EMBEDDED), 8);
                template.showText(String.valueOf(writer.getPageNumber()));
                template.endText();
            } catch (Exception ignored) {
            }
        }
    }
}
