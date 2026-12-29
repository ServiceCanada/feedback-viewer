package ca.gc.tbs.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ErrorKeywordServiceTest {

  private ErrorKeywordService errorKeywordService;

  @BeforeEach
  void setUp() {
    errorKeywordService = new ErrorKeywordService();
    errorKeywordService.init();
  }

  @Test
  void englishKeywordsMatchAnyApostropheStyle() {
    assertThat(errorKeywordService.containsErrorKeywords("I can't load the form", "en")).isTrue();
    assertThat(errorKeywordService.containsErrorKeywords("I can’t load the form", "en")).isTrue();
    assertThat(errorKeywordService.containsErrorKeywords("I can‘t load the form", "en")).isTrue();
    assertThat(errorKeywordService.containsErrorKeywords("I canʼt load the form", "en")).isTrue();
    // This keyword is stored with a curly apostrophe
    assertThat(errorKeywordService.containsErrorKeywords("The form couldn't be submitted", "en"))
        .isTrue();
  }

  @Test
  void frenchKeywordsMatchAnyApostropheStyle() {
    assertThat(errorKeywordService.containsErrorKeywords("Le site n'accepte pas ce format", "fr"))
        .isTrue();
    assertThat(errorKeywordService.containsErrorKeywords("Le site n’accepte pas ce format", "fr"))
        .isTrue();
  }

  @Test
  void commentsWithoutErrorKeywordsAreNotFlagged() {
    assertThat(errorKeywordService.containsErrorKeywords("The form loaded quickly", "en"))
        .isFalse();
  }

  @Test
  void keywordRegexMatchesAnyApostropheStyle() {
    Pattern pattern =
        Pattern.compile(errorKeywordService.getKeywordRegex(), Pattern.CASE_INSENSITIVE);

    assertThat(pattern.matcher("I can't load the form").find()).isTrue();
    assertThat(pattern.matcher("I can’t load the form").find()).isTrue();
    assertThat(pattern.matcher("Le site n'accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("Le site n’accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("The form loaded quickly").find()).isFalse();
  }
}
