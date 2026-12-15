package ca.gc.tbs.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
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

  public String cleanContent(String content) {
    if (content.isEmpty()) {
      return content;
    }
    content = StringUtils.normalizeSpace(content);

    var newContent = badWords.censor(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Profanity filtered");
    }

    newContent = this.cleanPostalCode(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Postal code cleaned");
    }

    newContent = this.cleanPhoneNumber(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Phone number cleaned");
    }

    newContent = this.cleanPassportNumber(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Passport number cleaned");
    }

    newContent = this.cleanSIN(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("SIN cleaned");
    }

    newContent = this.cleanEmailAddress(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Email address cleaned");
    }

    newContent = this.cleanStreetAddress(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Street address cleaned");
    }

    newContent = this.cleanNames(content);
    if (!newContent.contentEquals(content)) {
      content = newContent;
      logger.debug("Names cleaned");
    }

    return content;
  }

  private String cleanPostalCode(String content) {
    return POSTAL_CODE_PATTERN.matcher(content).replaceAll("### ###");
  }

  private String cleanPassportNumber(String content) {
    return PASSPORT_PATTERN.matcher(content).replaceAll("## ######");
  }

  private String cleanSIN(String content) {
    return SIN_PATTERN.matcher(content).replaceAll("### ### ###");
  }

  private String cleanPhoneNumber(String content) {
    content = PHONE_PATTERN_1.matcher(content).replaceAll("# ### ### ###");
    content = PHONE_PATTERN_2.matcher(content).replaceAll("# ### ### ###");
    return content;
  }

  private String cleanEmailAddress(String content) {
    return EMAIL_PATTERN.matcher(content).replaceAll("####@####.####");
  }

  private String cleanStreetAddress(String content) {
    content = ADDRESS_PATTERN_1.matcher(content).replaceAll("### #### ######");
    content = ADDRESS_PATTERN_2.matcher(content).replaceAll("### #### ######");
    content = ADDRESS_PATTERN_3.matcher(content).replaceAll("### #### ######");
    content = ADDRESS_PATTERN_4.matcher(content).replaceAll("### #### ######");
    return content;
  }

  /** Cleans person names from content using GLiNER entity recognition. */
  public String cleanNames(String content) {
    return cleanNames(content, nameFinder.find(content));
  }

  /** A person-name span as character offsets in the content, end exclusive. */
  record NameSpan(int start, int end) {}

  /**
   * Hashes the words of each name span with # of the same length, except words that stay visible: a
   * word of 3 letters or less, a cleanup word, a word inside a whole cleanup phrase, or an exact
   * allowed word.
   */
  String cleanNames(String content, List<NameSpan> spans) {
    if (spans.isEmpty()) {
      return content;
    }

    Set<String> allowedWords = getAllowedWords();

    // Process spans in reverse order to preserve character offsets
    var spanList = new ArrayList<>(spans);
    spanList.sort(Comparator.comparingInt(NameSpan::start).reversed());

    var sb = new StringBuilder(content);

    for (NameSpan span : spanList) {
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

      // Hash each run of consecutive hidden words as one block, so "John Smith" is one run of #
      int runStart = -1;
      int runEnd = -1;
      for (int i = 0; i < words.size(); i++) {
        MatchResult word = words.get(i);
        boolean visible =
            inPhrase[i]
                || isShortWord(word.group())
                || cleanupWords.containsWord(folded.get(i))
                || allowedWords.contains(word.group().trim().toLowerCase());
        if (visible) {
          hashRange(sb, runStart, runEnd);
          runStart = -1;
        } else {
          if (runStart < 0) {
            runStart = word.start();
          }
          runEnd = word.end();
        }
      }
      hashRange(sb, runStart, runEnd);
    }

    return sb.toString();
  }

  /** Counts letters and digits only, so "Al," is a short word. */
  private static boolean isShortWord(String word) {
    return word.codePoints().filter(Character::isLetterOrDigit).count() <= MAX_VISIBLE_WORD_LENGTH;
  }

  private static void hashRange(StringBuilder sb, int start, int end) {
    if (start >= 0) {
      sb.replace(start, end, "#".repeat(end - start));
    }
  }
}
