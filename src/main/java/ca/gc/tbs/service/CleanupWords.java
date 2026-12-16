package ca.gc.tbs.service;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ordinary words and phrases that stay visible inside a person-name span. Not a component: the
 * viewer never creates one, so it does not load the word lists. The cron job declares this as a
 * bean, and that is the load of the English and French dictionaries, the extra cleanup words, and
 * the cleanup phrases. Matching is not case sensitive, ignores accents, and ignores punctuation
 * around a word.
 */
public class CleanupWords {
  private static final Logger logger = LoggerFactory.getLogger(CleanupWords.class);

  private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
  private static final Pattern EDGE_PUNCTUATION =
      Pattern.compile("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$");
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");

  private final String directory;

  private final Set<String> words = new HashSet<>();
  private final Set<List<String>> phrases = new HashSet<>();

  // Phrase lengths in words, longest first
  private int[] phraseLengths = new int[0];

  public CleanupWords() {
    this("/cleanup/");
  }

  CleanupWords(String directory) {
    this.directory = directory;
  }

  @PostConstruct
  public void init() {
    try {
      for (String file : List.of("en.txt", "fr.txt", "extra_words.txt")) {
        readLines(file, words::add);
      }
      readLines("phrases.txt", line -> phrases.add(List.of(WHITESPACE.split(line))));
      phraseLengths =
          phrases.stream()
              .mapToInt(List::size)
              .boxed()
              .distinct()
              .sorted(Comparator.reverseOrder())
              .mapToInt(Integer::intValue)
              .toArray();
      logger.info("Cleanup words loaded: {} words, {} phrases", words.size(), phrases.size());
    } catch (IOException e) {
      throw new IllegalStateException("Could not load cleanup words from " + directory, e);
    }
  }

  /** Lowercases a word and drops its accents and surrounding punctuation, so "Québec," matches. */
  public static String fold(String word) {
    String decomposed = Normalizer.normalize(word.toLowerCase(), Normalizer.Form.NFKD);
    String stripped = COMBINING_MARKS.matcher(decomposed).replaceAll("");
    return EDGE_PUNCTUATION.matcher(stripped).replaceAll("");
  }

  /** True when the folded word is a cleanup word. */
  public boolean containsWord(String folded) {
    return words.contains(folded);
  }

  /**
   * True for each folded word that sits inside a consecutive run matching a whole cleanup phrase. A
   * word that is only one token of a phrase is not a hit on its own.
   */
  public boolean[] phraseHits(List<String> folded) {
    boolean[] hits = new boolean[folded.size()];
    for (int length : phraseLengths) {
      for (int i = 0; i + length <= folded.size(); i++) {
        if (phrases.contains(folded.subList(i, i + length))) {
          Arrays.fill(hits, i, i + length, true);
        }
      }
    }
    return hits;
  }

  private void readLines(String name, Consumer<String> sink) throws IOException {
    String path = directory + name;
    try (InputStream stream = getClass().getResourceAsStream(path)) {
      if (stream == null) {
        throw new IOException("Cleanup file not found at " + path);
      }
      var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
      String line;
      while ((line = reader.readLine()) != null) {
        line = line.strip();
        if (!line.isEmpty() && !line.startsWith("#")) {
          sink.accept(fold(line));
        }
      }
    }
  }
}
