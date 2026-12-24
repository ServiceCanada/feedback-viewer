package ca.gc.tbs.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class RegexUtilsTest {

  @Test
  void metacharactersAreMatchedLiterally() {
    String input = "https://a.ca/x?q=(1)|[2]{3}*+^$\\";
    Pattern pattern = Pattern.compile(RegexUtils.literal(input), Pattern.CASE_INSENSITIVE);

    assertThat(pattern.matcher("prefix " + input + " suffix").find()).isTrue();
    assertThat(pattern.matcher("https://aXca/x?q=1").find()).isFalse();
  }

  @Test
  void costlyOrInvalidPatternsBecomePlainText() {
    assertThat(Pattern.compile(RegexUtils.literal("(a+)+$")).matcher("aaaaaaaa").find()).isFalse();
    assertThat(Pattern.compile(RegexUtils.literal("(")).matcher("x(y").find()).isTrue();
  }

  @Test
  void plainTextAndNullAreUnchanged() {
    assertThat(RegexUtils.literal("canada.ca/en/services")).isEqualTo("canada\\.ca/en/services");
    assertThat(RegexUtils.literal("Taxes / Impôts")).isEqualTo("Taxes / Impôts");
    assertThat(RegexUtils.literal(null)).isNull();
  }

  @Test
  void commentSearchMatchesAnyApostropheStyle() {
    Pattern straight =
        Pattern.compile(RegexUtils.commentLiteral("can't"), Pattern.CASE_INSENSITIVE);
    Pattern curly = Pattern.compile(RegexUtils.commentLiteral("can’t"), Pattern.CASE_INSENSITIVE);

    for (String comment : List.of("I can't load", "I can’t load", "I can‘t load", "I canʼt load")) {
      assertThat(straight.matcher(comment).find()).isTrue();
      assertThat(curly.matcher(comment).find()).isTrue();
    }
    assertThat(straight.matcher("I cannot load").find()).isFalse();
  }

  @Test
  void frenchCommentSearchMatchesAnyApostropheStyle() {
    Pattern pattern =
        Pattern.compile(RegexUtils.commentLiteral("n'accepte pas"), Pattern.CASE_INSENSITIVE);

    assertThat(pattern.matcher("le site n'accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("le site n’accepte pas ce format").find()).isTrue();
  }

  @Test
  void commentSearchStillTreatsMetacharactersAsPlainText() {
    Pattern pattern =
        Pattern.compile(RegexUtils.commentLiteral("can't (load)"), Pattern.CASE_INSENSITIVE);

    assertThat(pattern.matcher("I can’t (load) the page").find()).isTrue();
    assertThat(pattern.matcher("I can't load the page").find()).isFalse();
    assertThat(RegexUtils.commentLiteral(null)).isNull();
  }
}
