package devPiolet.backend.services.indexing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import devPiolet.backend.services.ai.RagSettings;

@Component
public class CodeChunker {
    private final TokenTextSplitter splitter;
    private final CodeFileFilter fileFilter;

    public CodeChunker(
            @Value("${app.indexing.chunk-size:800}") int chunkSize,
            CodeFileFilter fileFilter) {
        // Spring AI splits by tokens; ~4 characters per token is a reasonable default for code.
        int chunkTokens = Math.max(50, chunkSize / 4);

        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(chunkTokens)
                .build();
        this.fileFilter = fileFilter;
    }

    public List<Document> chunkFile(String repoId, String filePath, String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        String language = fileFilter.detectLanguage(filePath);
        String header = "// File: " + filePath + "\n";

        String fullText = header + content;

        Document source = new Document(fullText, baseMetadata(repoId, filePath, language));
        List<Document> split = splitter.apply(List.of(source));
        List<int[]> lineRanges = findLineRanges(split, fullText, header.length(), content);

        return IntStream.range(0, split.size())
                .mapToObj(i -> withChunkIndex(split.get(i), repoId, filePath, language, i, lineRanges.get(i)))
                .toList();
    }

    /**
     * For each piece, finds where it sits in the file and returns its first and last line
     * (1-based, counted in the file itself, without our "// File:" header).
     * Null when a piece can't be found, so it just gets no line numbers.
     */
    private static List<int[]> findLineRanges(List<Document> pieces, String fullText, int headerLength, String content) {
        List<int[]> ranges = new ArrayList<>();
        int searchFrom = 0;
        for (Document piece : pieces) {
            String text = piece.getText();
            int start = (text == null || text.isEmpty()) ? -1 : fullText.indexOf(text, searchFrom);
            if (start < 0) {
                ranges.add(null);
                continue;
            }
            int end = start + text.length();                 // just after the piece's last character
            int from = Math.max(0, start - headerLength);    // a piece may begin inside the header
            int to = Math.max(from, end - headerLength - 1); // the piece's last character
            ranges.add(new int[] { lineNumberAt(content, from), lineNumberAt(content, to) });
            searchFrom = start + 1;                          // pieces come in order
        }
        return ranges;
    }

    /** The 1-based line number of the character at this position. */
    private static int lineNumberAt(String text, int index) {
        int line = 1;
        for (int i = 0; i < index && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }

    private static Map<String, Object> baseMetadata(String repoId, String filePath, String language) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(RagSettings.METADATA_REPO_ID, repoId);
        metadata.put("filePath", filePath);
        metadata.put("language", language);
        return metadata;
    }

    private static Document withChunkIndex(
            Document chunk,
            String repoId,
            String filePath,
            String language,
            int chunkIndex,
            int[] lineRange) {
        Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());
        metadata.put(RagSettings.METADATA_REPO_ID, repoId);
        metadata.put("filePath", filePath);
        metadata.put("language", language);
        metadata.put("chunkIndex", chunkIndex);
        if (lineRange != null) {
            metadata.put("startLine", lineRange[0]);
            metadata.put("endLine", lineRange[1]);
        }
        return new Document(chunk.getText(), metadata);
    }
}
