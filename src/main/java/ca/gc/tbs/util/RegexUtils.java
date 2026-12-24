package ca.gc.tbs.util;

public final class RegexUtils {

  private RegexUtils() {}

  public static String literal(String input) {
    if (input == null) {
      return null;
    }
    return input.replaceAll("([\\\\.^$|()\\[\\]{}*+?])", "\\\\$1");
  }

  // Phones and some keyboards type ’, ‘ or ʼ; comment search and keywords should match any of them
  public static String commentLiteral(String input) {
    String escaped = literal(input);
    if (escaped == null) {
      return null;
    }
    return escaped.replaceAll("['’‘ʼ]", "['’‘ʼ]");
  }
}
