package ca.gc.tbs.util;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.data.mongodb.core.query.Criteria;

/**
 * Maps the Page feedback {@code personal_info} value to a {@code problemDetails} criterion.
 *
 * <p>{@code personalInfoProcessed} only means the cleaning step ran, including comments where
 * nothing was removed. Matching uses the labels stored in the comment, plus {@code ##} for older
 * hash masks. Every mask written before labels, except a one-character name, contains at least two
 * consecutive hashes.
 */
public final class PersonalInfoFilter {

  // Same strings as ContentService.Label. That enum is package-private, and ContentService is not
  // a viewer bean, so the labels are copied here.
  private static final String NAME = "[NAME/NOM]";
  private static final String EMAIL = "[EMAIL/COURRIEL]";
  private static final String PHONE = "[PHONE/TÉLÉPHONE]";
  private static final String ADDRESS = "[ADDRESS/ADRESSE]";
  private static final String POSTAL_CODE = "[POSTAL CODE/CODE POSTAL]";
  private static final String SIN = "[SIN/NAS]";
  private static final String PASSPORT = "[PASSPORT/PASSEPORT]";
  // Older comments used hash masks: postal ### ###, SIN ### ### ###, phone # ### ### ###, address
  // ### #### ######, email ####@####.####, passport ## ######, and names as # repeated to the name
  // length. Two consecutive hashes match all of those except a one-character name.
  private static final String HASH_MASK = "##";

  private static final List<String> LABELS =
      List.of(NAME, EMAIL, PHONE, ADDRESS, POSTAL_CODE, SIN, PASSPORT);

  private static final Map<String, String> TYPE_LABELS =
      Map.of(
          "name", NAME,
          "email", EMAIL,
          "phone", PHONE,
          "address", ADDRESS,
          "postal", POSTAL_CODE,
          "sin", SIN,
          "passport", PASSPORT);

  private PersonalInfoFilter() {}

  /**
   * Returns a criterion for the given {@code personal_info} value, or {@code null} when the value
   * is empty or unknown so the page shows all comments.
   */
  public static Criteria criteria(String personalInfo) {
    if (personalInfo == null || personalInfo.isEmpty()) {
      return null;
    }
    if ("with".equals(personalInfo)) {
      return Criteria.where("problemDetails").regex(anyRemovalRegex());
    }
    if ("without".equals(personalInfo)) {
      // Empty problemDetails does not match the removal regex, so it counts as without removals.
      return Criteria.where("problemDetails").not().regex(anyRemovalRegex());
    }
    String label = TYPE_LABELS.get(personalInfo);
    if (label == null) {
      return null;
    }
    // Type filters look only for that bilingual label. Older comments used hash masks with no
    // reliable type, so they appear under with/without removals and never under a type.
    return Criteria.where("problemDetails").regex(Pattern.quote(label));
  }

  // Quoted so [ and ] in the labels are literal, not a character class.
  private static String anyRemovalRegex() {
    return Stream.concat(LABELS.stream(), Stream.of(HASH_MASK))
        .map(Pattern::quote)
        .collect(Collectors.joining("|"));
  }
}
