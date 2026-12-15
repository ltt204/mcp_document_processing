package individual.ltt204.services.parsing;

import java.io.File;
import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PDFParsingService implements IParsingService {
    private static final Logger log = LoggerFactory.getLogger(PDFParsingService.class);

    @Override
    public String parse(File file) throws RuntimeException, InterruptedException {

        try (PDDocument pdDocument = Loader.loadPDF(file)) {
            PDFTextStripper pdfStripper = new PDFTextStripper();
            StringBuilder outputFilePathBuilder = new StringBuilder();

            for (int page = 1; page <= pdDocument.getNumberOfPages(); page++) {
                log.info("PDFParsingService: Parsing page " + page + " of " + pdDocument.getNumberOfPages());
                if (Thread.currentThread().isInterrupted()) {
                    System.err.println("PDFParsingService: Thread was interrupted during parsing.");
                    throw new InterruptedException("Thread was interrupted during parsing.");
                }

                pdfStripper.setStartPage(page);
                pdfStripper.setEndPage(page);

                String pageText = pdfStripper.getText(pdDocument);
                outputFilePathBuilder.append(pageText);
            }

            return outputFilePathBuilder.toString();
        } catch (IOException e) {
            throw new RuntimeException("Error parsing the document: " + e.getMessage());
        }
    }

}
