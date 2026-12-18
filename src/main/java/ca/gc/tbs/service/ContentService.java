package ca.gc.tbs.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Not a component: the viewer never creates one, so it starts without the GLiNER model. The cron
 * job declares it as a bean.
 */
public class ContentService {
  private static final Logger logger = LoggerFactory.getLogger(ContentService.class);

  // Pre-compiled regex patterns for better performance
  private static final Pattern POSTAL_CODE_PATTERN =
      Pattern.compile("[A-Za-z]\\s*\\d\\s*[A-Za-z]\\s*[ -]?\\s*\\d\\s*[A-Za-z]\\s*\\d");
  private static final Pattern PASSPORT_PATTERN = Pattern.compile("\\b([A-Za-z]{2}\\s*\\d{6})\\b");
  private static final Pattern SIN_PATTERN =
      Pattern.compile("(\\d{3}\\s*\\d{3}\\s*\\d{3}|\\d{3}\\D*\\d{3}\\D*\\d{3})");
  private static final Pattern PHONE_PATTERN_1 =
      Pattern.compile("(\\+\\d{1,2}\\s?)?1?\\-?\\.?\\s?\\(?\\d{3}\\)?[\\s.-]?\\d{3}[\\s.-]?\\d{4}");
  private static final Pattern PHONE_PATTERN_2 =
      Pattern.compile(
          "(?:(?:\\+?1\\s*(?:[.-]\\s*)?)?(?:\\(\\s*([2-9]1[02-9]|[2-9][02-8]1|[2-9][02-8][02-9])\\s*\\)|([2-9]1[02-9]|[2-9][02-8]1|[2-9][02-8][02-9]))\\s*(?:[.-]\\s*)?)?([2-9]1[02-9]|[2-9][02-9]1|[2-9][02-9]{2})\\s*(?:[.-]\\s*)?([0-9]{4})(?:\\s*(?:#|x\\.?|ext\\.?|extension)\\s*(\\d+))?");
  private static final Pattern EMAIL_PATTERN =
      Pattern.compile(
          "([a-zA-Z0-9_+\\-\\.]+)\\s*@\\s*([a-zA-Z0-9_\\-\\.]+)(?:\\s*[\\.,]\\s*([a-zA-Z]{0,10}))?");

  // Address patterns for English and French street addresses (Patterns A, B, C, D)

  // Pattern A: NUMBER + (DIRECTION) + WORD(S) + SUFFIX + (DIRECTION)
  private static final Pattern ADDRESS_PATTERN_1 =
      Pattern.compile(
          "(?i)\\b(\\d{1,6}[A-Za-zÀ-ÿ]?)\\s+"
              + "(?:(?:n|s|e|w|ne|nw|se|sw|o|no|so|north|south|east|west)\\s+)?"
              + "(?:(?:\\d{1,2}(?:st|nd|rd|th)|[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ''\\-]*)(?:\\s+(?:\\d{1,2}(?:st|nd|rd|th)|[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ''\\-]*)){0,3})\\s+"
              + "(?:street|avenue|road|drive|boulevard|lane|court|place|terrace|parkway|circle|highway|way|loop|trail|pike|row|crescent|close|point|green|grove|gate|heights|landing|link|manor|park|ridge|rise|square|view|walk|crossing|meadow|garden|gardens|glen|heath|hollow|knoll|mews|village|shore|shores|hill|hills|acres|valley|rue|chemin|route|terrasse|rang|promenade|cours|voie|terrain|all[ée]e?|st|ave|av|av\\.|rd|dr|blvd|boul|boul\\.|ln|ct|pl|ter|terr|pkwy|cir|ci|hwy|wy|trl|cres|cr|cl|pt|gr|gv|ga|ht|hts|ld|lk|mr|pa|pk|rg|ri|rw|sq|tc|vi|vw|wk|co|ba|bv|hl|tr|cv|li|me|gd|mt|ca|gw|ce|he|sm|rp|al|ch|ch\\.|chem|chem\\.|rte|all\\.|allee|prom|prom\\.)"
              + "(?:\\s+(?:n|s|e|w|ne|nw|se|sw|o|no|so|north|south|east|west))?\\b");

  // Pattern B: NUMBER + SUFFIX + (FR_ARTICLES) + WORD(S)
  private static final Pattern ADDRESS_PATTERN_2 =
      Pattern.compile(
          "(?i)\\b(\\d{1,6}[A-Za-zÀ-ÿ]?),?\\s+"
              + "(?:street|avenue|road|drive|boulevard|lane|court|place|terrace|parkway|circle|highway|way|loop|trail|pike|row|crescent|close|point|green|grove|gate|heights|landing|link|manor|park|ridge|rise|square|view|walk|crossing|meadow|garden|gardens|glen|heath|hollow|knoll|mews|village|shore|shores|hill|hills|acres|valley|rue|chemin|route|terrasse|rang|promenade|cours|voie|terrain|all[ée]e?|st|ave|av|av\\.|rd|dr|blvd|boul|boul\\.|ln|ct|pl|ter|terr|pkwy|cir|ci|hwy|wy|trl|cres|cr|cl|pt|gr|gv|ga|ht|hts|ld|lk|mr|pa|pk|rg|ri|rw|sq|tc|vi|vw|wk|co|ba|bv|hl|tr|cv|li|me|gd|mt|ca|gw|ce|he|sm|rp|al|ch|ch\\.|chem|chem\\.|rte|all\\.|allee|prom|prom\\.)\\s+"
              + "(?:de\\s+la\\s+|du\\s+|des\\s+|de\\s+|le\\s+|la\\s+|les\\s+|d'|l')?"
              + "(?:(?:\\d{1,2}(?:st|nd|rd|th)|[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ''\\-]*)(?:\\s+(?:\\d{1,2}(?:st|nd|rd|th)|[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ''\\-]*)){0,3})\\b");

  // Pattern C: NUMBER + SUFFIX
  private static final Pattern ADDRESS_PATTERN_3 =
      Pattern.compile(
          "(?i)\\b(\\d{1,6}[A-Za-zÀ-ÿ]?)\\s+"
              + "(?:street|avenue|road|drive|boulevard|lane|court|place|terrace|parkway|circle|highway|way|loop|trail|pike|row|crescent|close|point|green|grove|gate|heights|landing|link|manor|park|ridge|rise|square|view|walk|crossing|meadow|garden|gardens|glen|heath|hollow|knoll|mews|village|shore|shores|hill|hills|acres|valley|rue|chemin|route|terrasse|rang|promenade|cours|voie|terrain|all[ée]e?|st|ave|av|av\\.|rd|dr|blvd|boul|boul\\.|ln|ct|pl|ter|terr|pkwy|cir|ci|hwy|wy|trl|cres|cr|cl|pt|gr|gv|ga|ht|hts|ld|lk|mr|pa|pk|rg|ri|rw|sq|tc|vi|vw|wk|co|ba|bv|hl|tr|cv|li|me|gd|mt|ca|gw|ce|he|sm|rp|al|ch|ch\\.|chem|chem\\.|rte|all\\.|allee|prom|prom\\.)\\b");

  // Pattern D: SUFFIX + NUMBER
  private static final Pattern ADDRESS_PATTERN_4 =
      Pattern.compile(
          "(?i)\\b(?:street|avenue|road|drive|boulevard|lane|court|place|terrace|parkway|circle|highway|way|loop|trail|pike|row|crescent|close|point|green|grove|gate|heights|landing|link|manor|park|ridge|rise|square|view|walk|crossing|meadow|garden|gardens|glen|heath|hollow|knoll|mews|village|shore|shores|hill|hills|acres|valley|rue|chemin|route|terrasse|rang|promenade|cours|voie|terrain|all[ée]e?|st|ave|av|av\\.|rd|dr|blvd|boul|boul\\.|ln|ct|pl|ter|terr|pkwy|cir|ci|hwy|wy|trl|cres|cr|cl|pt|gr|gv|ga|ht|hts|ld|lk|mr|pa|pk|rg|ri|rw|sq|tc|vi|vw|wk|co|ba|bv|hl|tr|cv|li|me|gd|mt|ca|gw|ce|he|sm|rp|al|ch|ch\\.|chem|chem\\.|rte|all\\.|allee|prom|prom\\.)\\s+(\\d{1,6}[A-Za-zÀ-ÿ]?)\\b");

  /** What replaces each kind of personal information, in the comment's language. */
  enum Label {
    NAME("[NAME]", "[NOM]"),
    EMAIL("[EMAIL]", "[COURRIEL]"),
    PHONE("[PHONE]", "[TÉLÉPHONE]"),
    ADDRESS("[ADDRESS]", "[ADRESSE]"),
    POSTAL_CODE("[POSTAL CODE]", "[CODE POSTAL]"),
    SIN("[SIN]", "[NAS]"),
    PASSPORT("[PASSPORT]", "[PASSEPORT]");

    private final String english;
    private final String french;

    Label(String english, String french) {
      this.english = english;
      this.french = french;
    }

    String in(LabelLanguage language) {
      return language == LabelLanguage.FRENCH ? french : english;
    }
  }

  /** The language of the labels, which follows the comment's language. */
  enum LabelLanguage {
    ENGLISH,
    FRENCH;

    /** French for "fr", English for anything else, including a missing language. */
    static LabelLanguage of(String language) {
      return "fr".equalsIgnoreCase(language) ? FRENCH : ENGLISH;
    }
  }

  // A label already in the content, so name cleaning leaves it alone
  private static final Pattern LABEL_PATTERN =
      Pattern.compile(
          Arrays.stream(Label.values())
              .flatMap(label -> Stream.of(label.english, label.french))
              .map(Pattern::quote)
              .collect(Collectors.joining("|")));

  // Words inside a person-name span
  private static final Pattern WORD_PATTERN = Pattern.compile("\\S+");

  // Words this short stay visible inside a person-name span
  private static final int MAX_VISIBLE_WORD_LENGTH = 3;

  private final BadWords badWords;
  private final CleanupWords cleanupWords;
  private final GlinerNameFinder nameFinder;

  public ContentService(BadWords badWords, CleanupWords cleanupWords, GlinerNameFinder nameFinder) {
    this.badWords = badWords;
    this.cleanupWords = cleanupWords;
    this.nameFinder = nameFinder;
  }

  private Set<String> getAllowedWords() {
    return badWords.getAllowedWords();
  }

  /** Cleans with English labels. Kept for callers that do not pass the comment's language. */
  public String cleanContent(String content) {
    return cleanContent(content, "en");
  }

  /**
   * Replaces personal information with a label saying what was hidden, such as [PHONE]. The labels
   * are French when the language is "fr" and English otherwise.
   */
  public String cleanContent(String content, String language) {
    if (content.isEmpty()) {
      return content;
    }
    LabelLanguage labelLanguage = LabelLanguage.of(language);
    content = StringUtils.normalizeSpace(content);

    var newContent = badWords.censor(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Profanity filtered");
    }

    newContent = this.cleanPostalCode(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Postal code cleaned");
    }

    newContent = this.cleanPhoneNumber(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Phone number cleaned");
    }

    newContent = this.cleanPassportNumber(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Passport number cleaned");
    }

    newContent = this.cleanSIN(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("SIN cleaned");
    }

    newContent = this.cleanEmailAddress(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Email address cleaned");
    }

    newContent = this.cleanStreetAddress(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Street address cleaned");
    }

    newContent = this.cleanNames(content, labelLanguage);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Names cleaned");
    }

    return content;
  }

  private String cleanPostalCode(String content, LabelLanguage labelLanguage) {
    return replaceAll(POSTAL_CODE_PATTERN, content, Label.POSTAL_CODE.in(labelLanguage));
  }

  private String cleanPassportNumber(String content, LabelLanguage labelLanguage) {
    return replaceAll(PASSPORT_PATTERN, content, Label.PASSPORT.in(labelLanguage));
  }

  private String cleanSIN(String content, LabelLanguage labelLanguage) {
    return replaceAll(SIN_PATTERN, content, Label.SIN.in(labelLanguage));
  }

  private String cleanPhoneNumber(String content, LabelLanguage labelLanguage) {
    String label = Label.PHONE.in(labelLanguage);
    content = replaceAll(PHONE_PATTERN_1, content, label);
    return replaceAll(PHONE_PATTERN_2, content, label);
  }

  private String cleanEmailAddress(String content, LabelLanguage labelLanguage) {
    return replaceAll(EMAIL_PATTERN, content, Label.EMAIL.in(labelLanguage));
  }

  private String cleanStreetAddress(String content, LabelLanguage labelLanguage) {
    String label = Label.ADDRESS.in(labelLanguage);
    content = replaceAll(ADDRESS_PATTERN_1, content, label);
    content = replaceAll(ADDRESS_PATTERN_2, content, label);
    content = replaceAll(ADDRESS_PATTERN_3, content, label);
    return replaceAll(ADDRESS_PATTERN_4, content, label);
  }

  /**
   * Replaces each match with the label, keeping whitespace the match took at either end: the phone
   * pattern takes the space before a number, which would join the label to the word before it.
   */
  private static String replaceAll(Pattern pattern, String content, String label) {
    return pattern
        .matcher(content)
        .replaceAll(
            match -> {
              String text = match.group();
              String before = text.substring(0, text.length() - text.stripLeading().length());
              String after = text.substring(text.stripTrailing().length());
              return Matcher.quoteReplacement(before + label + after);
            });
  }

  /** Cleans person names from content using GLiNER entity recognition, with English labels. */
  public String cleanNames(String content) {
    return cleanNames(content, LabelLanguage.ENGLISH);
  }

  private String cleanNames(String content, LabelLanguage labelLanguage) {
    return cleanNames(content, nameFinder.find(content), labelLanguage);
  }

  /** A person-name span as character offsets in the content, end exclusive. */
  record NameSpan(int start, int end) {}

  /** {@link #cleanNames(String, List, LabelLanguage)} with English labels. */
  String cleanNames(String content, List<NameSpan> spans) {
    return cleanNames(content, spans, LabelLanguage.ENGLISH);
  }

  /**
   * Replaces the words of each name span with the name label, except words that stay visible: a
   * word of 3 letters or less, a cleanup word, a word inside a whole cleanup phrase, an exact
   * allowed word, or a label put there by an earlier step. Consecutive hidden words get one label,
   * so "John Smith" becomes "[NAME]".
   */
  String cleanNames(String content, List<NameSpan> spans, LabelLanguage labelLanguage) {
    if (spans.isEmpty()) {
      return content;
    }

    Set<String> allowedWords = getAllowedWords();
    List<MatchResult> labels = LABEL_PATTERN.matcher(content).results().toList();

    // Runs of hidden words as [start, end], in content order
    var hidden = new ArrayList<int[]>();
    for (NameSpan span : mergeOverlapping(spans)) {
      var words = new ArrayList<MatchResult>();
      var matcher = WORD_PATTERN.matcher(content).region(span.start(), span.end());
      while (matcher.find()) {
        words.add(matcher.toMatchResult());
      }

      var folded = new ArrayList<String>();
      for (MatchResult word : words) {
        folded.add(CleanupWords.fold(word.group()));
      }
      boolean[] inPhrase = cleanupWords.phraseHits(folded);

      int runStart = -1;
      int runEnd = -1;
      for (int i = 0; i < words.size(); i++) {
        MatchResult word = words.get(i);
        boolean visible =
            inPhrase[i]
                || isShortWord(word.group())
                || cleanupWords.containsWord(folded.get(i))
                || allowedWords.contains(word.group().trim().toLowerCase())
                || isInsideLabel(word, labels);
        if (visible) {
          if (runStart >= 0) {
            hidden.add(new int[] {runStart, runEnd});
          }
          runStart = -1;
        } else {
          if (runStart < 0) {
            runStart = word.start();
          }
          runEnd = word.end();
        }
      }
      if (runStart >= 0) {
        hidden.add(new int[] {runStart, runEnd});
      }
    }

    // A label changes the text length, so replace from the end to keep earlier offsets valid
    String label = Label.NAME.in(labelLanguage);
    var sb = new StringBuilder(content);
    for (int i = hidden.size() - 1; i >= 0; i--) {
      sb.replace(hidden.get(i)[0], hidden.get(i)[1], label);
    }
    return sb.toString();
  }

  /** Sorted by start, with overlapping spans joined, so no text gets two labels. */
  private static List<NameSpan> mergeOverlapping(List<NameSpan> spans) {
    var sorted = new ArrayList<>(spans);
    sorted.sort(Comparator.comparingInt(NameSpan::start));
    var merged = new ArrayList<NameSpan>();
    for (NameSpan span : sorted) {
      if (!merged.isEmpty() && span.start() < merged.getLast().end()) {
        NameSpan last = merged.removeLast();
        merged.add(new NameSpan(last.start(), Math.max(last.end(), span.end())));
      } else {
        merged.add(span);
      }
    }
    return merged;
  }

  private static boolean isInsideLabel(MatchResult word, List<MatchResult> labels) {
    for (MatchResult label : labels) {
      if (word.start() >= label.start() && word.end() <= label.end()) {
        return true;
      }
    }
    return false;
  }

  /** Counts letters and digits only, so "Al," is a short word. */
  private static boolean isShortWord(String word) {
    return word.codePoints().filter(Character::isLetterOrDigit).count() <= MAX_VISIBLE_WORD_LENGTH;
  }
}
