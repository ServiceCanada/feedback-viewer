package ca.gc.tbs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.gc.tbs.service.ContentService.NameSpan;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContentServiceTest {

  private BadWords badWords;
  private GlinerNameFinder nameFinder;
  private ContentService contentService;

  @BeforeEach
  void setUp() {
    badWords = mock(BadWords.class);
    when(badWords.getAllowedWords()).thenReturn(Set.of());
    // Small cleanup index: teacher, enseignant, quebec, and the phrase "prince edward island"
    CleanupWords cleanupWords = new CleanupWords("/cleanup-test/");
    cleanupWords.init();
    // The GLiNER model is not loaded in unit tests, so the finder is a mock
    nameFinder = mock(GlinerNameFinder.class);
    contentService = new ContentService(badWords, cleanupWords, nameFinder);
  }

  @Test
  void cleansTheSpansTheNameFinderReturns() {
    String content = "I spoke with John Smith about my file.";
    when(nameFinder.find(content)).thenReturn(List.of(new NameSpan(13, 23)));

    assertThat(contentService.cleanNames(content))
        .isEqualTo("I spoke with [NAME/NOM] about my file.");
  }

  @Test
  void propagatesANameFinderErrorInsteadOfSkippingNameCleaning() {
    when(nameFinder.find("John Smith")).thenThrow(new IllegalStateException("inference failed"));

    assertThatThrownBy(() -> contentService.cleanNames("John Smith"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void peelLabelsARepeatedNameAtBothSpans() {
    String content = "John Smith called me. Later John Smith called again.";

    String cleaned =
        contentService.cleanNames(content, List.of(new NameSpan(0, 10), new NameSpan(28, 38)));

    assertThat(cleaned).isEqualTo("[NAME/NOM] called me. Later [NAME/NOM] called again.");
  }

  @Test
  void peelLeavesASpanOfOnlyCleanupWordsVisible() {
    String content = "Ask Teacher Enseignant today.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(4, 22)))).isEqualTo(content);
  }

  @Test
  void peelKeepsACleanupWordWithTrailingPunctuation() {
    String content = "John teacher, Smith said hi.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 19))))
        .isEqualTo("[NAME/NOM] teacher, [NAME/NOM] said hi.");
  }

  @Test
  void peelKeepsACleanupWordInTheMiddleOfASpan() {
    String content = "John teacher Smith said hi.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 18))))
        .isEqualTo("[NAME/NOM] teacher [NAME/NOM] said hi.");
  }

  @Test
  void peelKeepsAPhraseInsideALongerSpan() {
    String content = "I met Prince Edward Island Sarah there.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(6, 32))))
        .isEqualTo("I met Prince Edward Island [NAME/NOM] there.");
  }

  @Test
  void peelLabelsAPhraseTokenThatIsTheWholeSpan() {
    String content = "Edward called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 6))))
        .isEqualTo("[NAME/NOM] called.");
  }

  @Test
  void peelLeavesContentWithNoSpansUnchanged() {
    String content = "John Smith called me.";

    assertThat(contentService.cleanNames(content, List.of())).isEqualTo(content);
  }

  @Test
  void peelKeepsAnAllowedWordThatIsNotInTheCleanupIndex() {
    when(badWords.getAllowedWords()).thenReturn(Set.of("teacher"));
    var service = new ContentService(badWords, new CleanupWords(), nameFinder);

    assertThat(service.cleanNames("John teacher Smith said hi.", List.of(new NameSpan(0, 18))))
        .isEqualTo("[NAME/NOM] teacher [NAME/NOM] said hi.");
  }

  @Test
  void peelDoesNotPeelATokenOutOfAMultiWordAllowedEntry() {
    when(badWords.getAllowedWords()).thenReturn(Set.of("mary anne"));

    assertThat(contentService.cleanNames("Mary Anne Smith called.", List.of(new NameSpan(0, 15))))
        .isEqualTo("[NAME/NOM] called.");
  }

  @Test
  void peelKeepsWordsOfThreeLettersOrLess() {
    String content = "Mary Ann Li Smith called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 17))))
        .isEqualTo("[NAME/NOM] Ann Li [NAME/NOM] called.");
  }

  @Test
  void peelIgnoresPunctuationWhenCountingLetters() {
    String content = "Smith, Al. called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 10))))
        .isEqualTo("[NAME/NOM] Al. called.");
  }

  @Test
  void peelCleanupMatchIgnoresCaseAndAccents() {
    String content = "TEACHER Teacher Québec Smith";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 28))))
        .isEqualTo("TEACHER Teacher Québec [NAME/NOM]");
  }

  @Test
  void peelLabelsPersonalNamesThatAreAlsoOrdinaryWords() {
    CleanupWords words = new CleanupWords();
    words.init();
    var service = new ContentService(badWords, words, nameFinder);

    assertThat(words.containsWord("teacher")).isTrue();
    assertThat(words.containsWord("john")).isFalse();
    assertThat(words.containsWord("smith")).isFalse();
    assertThat(words.containsWord("marie")).isFalse();
    assertThat(words.containsWord("jean")).isFalse();
    assertThat(words.containsWord("fortin")).isFalse();
    assertThat(words.containsWord("mercier")).isFalse();
    assertThat(words.containsWord("boucher")).isFalse();
    assertThat(words.containsWord("poirier")).isFalse();
    assertThat(words.containsWord("gilles")).isFalse();
    assertThat(words.containsWord("guillaume")).isFalse();
    assertThat(words.containsWord("thompson")).isFalse();
    assertThat(words.containsWord("brandon")).isFalse();
    assertThat(words.containsWord("victoria")).isFalse();
    assertThat(words.containsWord("jordan")).isFalse();
    assertThat(words.containsWord("benjamin")).isFalse();

    assertThat(service.cleanNames("John Smith called.", List.of(new NameSpan(0, 10))))
        .isEqualTo("[NAME/NOM] called.");
    assertThat(service.cleanNames("Marie Jean called.", List.of(new NameSpan(0, 10))))
        .isEqualTo("[NAME/NOM] called.");
    assertThat(service.cleanNames("Guillaume Fortin called.", List.of(new NameSpan(0, 16))))
        .isEqualTo("[NAME/NOM] called.");
    assertThat(service.cleanNames("Gilles Mercier called.", List.of(new NameSpan(0, 14))))
        .isEqualTo("[NAME/NOM] called.");
    assertThat(service.cleanNames("Victoria Jordan called.", List.of(new NameSpan(0, 15))))
        .isEqualTo("[NAME/NOM] called.");
    // Three-letter words stay visible. Ken is kept by that rule; Thompson is a name.
    assertThat(service.cleanNames("Ken Thompson called.", List.of(new NameSpan(0, 12))))
        .isEqualTo("Ken [NAME/NOM] called.");
    assertThat(
            service.cleanNames(
                "I met Prince Edward Island Sarah there.", List.of(new NameSpan(6, 32))))
        .isEqualTo("I met Prince Edward Island [NAME/NOM] there.");
  }

  @Test
  void labelsEachKindOfPersonalInfoInBothLanguages() {
    passProfanityThrough();

    assertThat(
            contentService.cleanContent("Email me at jane.doe@example.com or call 613-555-0199."))
        .isEqualTo("Email me at [EMAIL/COURRIEL] or call [PHONE/TÉLÉPHONE].");
    assertThat(
            contentService.cleanContent(
                "My postal code K1A 0B1 and SIN 046 454 286 were rejected."))
        .isEqualTo("My postal code [POSTAL CODE/CODE POSTAL] and SIN [SIN/NAS] were rejected.");
    assertThat(contentService.cleanContent("My passport AB123456 expired."))
        .isEqualTo("My passport [PASSPORT/PASSEPORT] expired.");
    assertThat(contentService.cleanContent("I live at 123 Main Street now."))
        .isEqualTo("I live at [ADDRESS/ADRESSE] now.");
    assertThat(contentService.cleanContent("J'habite au 123 rue Principale."))
        .isEqualTo("J'habite au [ADDRESS/ADRESSE].");
  }

  @Test
  void labelsNamesFoundInTheCleanedContent() {
    passProfanityThrough();
    when(nameFinder.find("Je suis Marie Tremblay.")).thenReturn(List.of(new NameSpan(8, 22)));

    assertThat(contentService.cleanContent("Je suis Marie Tremblay."))
        .isEqualTo("Je suis [NAME/NOM].");
  }

  @Test
  void peelGivesOverlappingSpansOneLabel() {
    String content = "John Smith Jones called.";

    assertThat(
            contentService.cleanNames(
                content, List.of(new NameSpan(5, 16), new NameSpan(0, 10), new NameSpan(5, 10))))
        .isEqualTo("[NAME/NOM] called.");
  }

  @Test
  void peelLeavesAnEarlierLabelVisible() {
    assertThat(
            contentService.cleanNames(
                "[EMAIL/COURRIEL] Smith wrote.", List.of(new NameSpan(0, 22))))
        .isEqualTo("[EMAIL/COURRIEL] [NAME/NOM] wrote.");
    // A label with spaces is several words, and each stays visible
    assertThat(
            contentService.cleanNames(
                "[POSTAL CODE/CODE POSTAL] Tremblay a écrit.", List.of(new NameSpan(0, 34))))
        .isEqualTo("[POSTAL CODE/CODE POSTAL] [NAME/NOM] a écrit.");
  }

  /** BadWords is a mock, so censor returns null unless stubbed. */
  private void passProfanityThrough() {
    when(badWords.censor(anyString())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void peelAllowedMatchIgnoresCaseButNotAccents() {
    when(badWords.getAllowedWords()).thenReturn(Set.of("josé", "rene"));

    assertThat(contentService.cleanNames("JOSÉ René Smith", List.of(new NameSpan(0, 15))))
        .isEqualTo("JOSÉ [NAME/NOM]");
  }
}
