package ca.gc.tbs.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.mongodb.core.query.Criteria;

class PersonalInfoFilterTest {

  private static final List<String> LABELS =
      List.of(
          "[NAME/NOM]",
          "[EMAIL/COURRIEL]",
          "[PHONE/TÉLÉPHONE]",
          "[ADDRESS/ADRESSE]",
          "[POSTAL CODE/CODE POSTAL]",
          "[SIN/NAS]",
          "[PASSPORT/PASSEPORT]");

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"all", "WITH", "unknown", "personal_info"})
  void emptyOrUnknownAddsNoCriterion(String personalInfo) {
    assertThat(PersonalInfoFilter.criteria(personalInfo)).isNull();
  }

  @Test
  void withRemovalsMatchesEveryLabelAndTheHashMask() {
    String regex = regexOf(PersonalInfoFilter.criteria("with"));
    Pattern pattern = Pattern.compile(regex);

    for (String label : LABELS) {
      assertThat(regex).contains(Pattern.quote(label));
      assertThat(pattern.matcher("before " + label + " after").find()).isTrue();
    }
    assertThat(regex).contains(Pattern.quote("##"));
    assertThat(pattern.matcher("hidden ### here").find()).isTrue();
    assertThat(pattern.matcher("no markers").find()).isFalse();
    assertThat(pattern.matcher("item #4").find()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "### ###",
        "### ### ###",
        "# ### ### ###",
        "### #### ######",
        "####@####.####",
        "## ######",
        "##",
        "####",
        "##########"
      })
  void withRemovalsMatchesEveryOlderHashMask(String mask) {
    Pattern pattern = Pattern.compile(regexOf(PersonalInfoFilter.criteria("with")));

    assertThat(pattern.matcher("before " + mask + " after").find()).isTrue();
  }

  @Test
  void withoutRemovalsUsesNotOnTheSameCombinedRegex() {
    Document query = PersonalInfoFilter.criteria("without").getCriteriaObject();
    Document field = (Document) query.get("problemDetails");

    assertThat(field).containsKey("$not");
    assertThat(regexFrom(field.get("$not")))
        .isEqualTo(regexOf(PersonalInfoFilter.criteria("with")));
  }

  @ParameterizedTest
  @CsvSource({
    "name, [NAME/NOM]",
    "email, [EMAIL/COURRIEL]",
    "phone, [PHONE/TÉLÉPHONE]",
    "address, [ADDRESS/ADRESSE]",
    "postal, [POSTAL CODE/CODE POSTAL]",
    "sin, [SIN/NAS]",
    "passport, [PASSPORT/PASSEPORT]"
  })
  void typeOptionsMatchOnlyThatLabel(String personalInfo, String label) {
    String regex = regexOf(PersonalInfoFilter.criteria(personalInfo));
    Pattern pattern = Pattern.compile(regex);

    assertThat(regex).isEqualTo(Pattern.quote(label));
    assertThat(pattern.matcher("kept " + label).find()).isTrue();
    assertThat(regex).doesNotContain(Pattern.quote("##"));
    assertThat(pattern.matcher("hidden ## here").find()).isFalse();
    assertThat(pattern.matcher("hidden ### here").find()).isFalse();
    for (String other : LABELS) {
      if (!other.equals(label)) {
        assertThat(pattern.matcher(other).find()).isFalse();
      }
    }
  }

  @Test
  void labelsAreQuotedSoBracketsAreLiteral() {
    String withRegex = regexOf(PersonalInfoFilter.criteria("with"));
    Pattern withPattern = Pattern.compile(withRegex);
    Pattern namePattern = Pattern.compile(regexOf(PersonalInfoFilter.criteria("name")));

    // Unquoted, [NAME/NOM] is a character class and would match a single letter such as N.
    assertThat(withPattern.matcher("N").find()).isFalse();
    assertThat(namePattern.matcher("N").find()).isFalse();
    assertThat(namePattern.matcher("[NAME/NOM]").find()).isTrue();
    assertThat(withRegex).contains("\\Q[NAME/NOM]\\E");
  }

  private static String regexOf(Criteria criteria) {
    Object value = criteria.getCriteriaObject().get("problemDetails");
    return regexFrom(value);
  }

  private static String regexFrom(Object value) {
    if (value instanceof Pattern pattern) {
      return pattern.pattern();
    }
    if (value instanceof Document document && document.get("$regex") instanceof Pattern pattern) {
      return pattern.pattern();
    }
    if (value instanceof Document document && document.get("$regex") instanceof String regex) {
      return regex;
    }
    if (value instanceof String regex) {
      return regex;
    }
    throw new AssertionError("No regex in " + value);
  }
}
