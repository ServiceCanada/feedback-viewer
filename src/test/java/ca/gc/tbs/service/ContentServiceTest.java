package ca.gc.tbs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.gc.tbs.service.ContentService.LabelLanguage;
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

    assertThat(contentService.cleanNames(content)).isEqualTo("I spoke with [NAME] about my file.");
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

    assertThat(cleaned).isEqualTo("[NAME] called me. Later [NAME] called again.");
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
        .isEqualTo("[NAME] teacher, [NAME] said hi.");
  }

  @Test
  void peelKeepsACleanupWordInTheMiddleOfASpan() {
    String content = "John teacher Smith said hi.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 18))))
        .isEqualTo("[NAME] teacher [NAME] said hi.");
  }

  @Test
  void peelKeepsAPhraseInsideALongerSpan() {
    String content = "I met Prince Edward Island Sarah there.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(6, 32))))
        .isEqualTo("I met Prince Edward Island [NAME] there.");
  }

  @Test
  void peelLabelsAPhraseTokenThatIsTheWholeSpan() {
    String content = "Edward called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 6))))
        .isEqualTo("[NAME] called.");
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
        .isEqualTo("[NAME] teacher [NAME] said hi.");
  }

  @Test
  void peelDoesNotPeelATokenOutOfAMultiWordAllowedEntry() {
    when(badWords.getAllowedWords()).thenReturn(Set.of("mary anne"));

    assertThat(contentService.cleanNames("Mary Anne Smith called.", List.of(new NameSpan(0, 15))))
        .isEqualTo("[NAME] called.");
  }

  @Test
  void peelKeepsWordsOfThreeLettersOrLess() {
    String content = "Mary Ann Li Smith called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 17))))
        .isEqualTo("[NAME] Ann Li [NAME] called.");
  }

  @Test
  void peelIgnoresPunctuationWhenCountingLetters() {
    String content = "Smith, Al. called.";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 10))))
        .isEqualTo("[NAME] Al. called.");
  }

  @Test
  void peelCleanupMatchIgnoresCaseAndAccents() {
    String content = "TEACHER Teacher Québec Smith";

    assertThat(contentService.cleanNames(content, List.of(new NameSpan(0, 28))))
        .isEqualTo("TEACHER Teacher Québec [NAME]");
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
        .isEqualTo("[NAME] called.");
    assertThat(service.cleanNames("Marie Jean called.", List.of(new NameSpan(0, 10))))
        .isEqualTo("[NAME] called.");
    assertThat(service.cleanNames("Guillaume Fortin called.", List.of(new NameSpan(0, 16))))
        .isEqualTo("[NAME] called.");
    assertThat(service.cleanNames("Gilles Mercier called.", List.of(new NameSpan(0, 14))))
        .isEqualTo("[NAME] called.");
    assertThat(service.cleanNames("Victoria Jordan called.", List.of(new NameSpan(0, 15))))
        .isEqualTo("[NAME] called.");
    // Three-letter words stay visible. Ken is kept by that rule; Thompson is a name.
    assertThat(service.cleanNames("Ken Thompson called.", List.of(new NameSpan(0, 12))))
        .isEqualTo("Ken [NAME] called.");
    assertThat(
            service.cleanNames(
                "I met Prince Edward Island Sarah there.", List.of(new NameSpan(6, 32))))
        .isEqualTo("I met Prince Edward Island [NAME] there.");
  }

  @Test
  void labelsEachKindOfPersonalInfoInEnglish() {
    passProfanityThrough();

    assertThat(
            contentService.cleanContent(
                "Email me at jane.doe@example.com or call 613-555-0199.", "en"))
        .isEqualTo("Email me at [EMAIL] or call [PHONE].");
    assertThat(
            contentService.cleanContent(
                "My postal code K1A 0B1 and SIN 046 454 286 were rejected.", "en"))
        .isEqualTo("My postal code [POSTAL CODE] and SIN [SIN] were rejected.");
    assertThat(contentService.cleanContent("My passport AB123456 expired.", "en"))
        .isEqualTo("My passport [PASSPORT] expired.");
    assertThat(contentService.cleanContent("I live at 123 Main Street now.", "en"))
        .isEqualTo("I live at [ADDRESS] now.");
  }

  @Test
  void labelsEachKindOfPersonalInfoInFrench() {
    passProfanityThrough();

    assertThat(
            contentService.cleanContent(
                "Écrivez à jane.doe@example.com ou appelez 613-555-0199.", "fr"))
        .isEqualTo("Écrivez à [COURRIEL] ou appelez [TÉLÉPHONE].");
    assertThat(contentService.cleanContent("Mon code postal K1A 0B1 et NAS 046 454 286.", "fr"))
        .isEqualTo("Mon code postal [CODE POSTAL] et NAS [NAS].");
    assertThat(contentService.cleanContent("Mon passeport AB123456 est expiré.", "fr"))
        .isEqualTo("Mon passeport [PASSEPORT] est expiré.");
    assertThat(contentService.cleanContent("J'habite au 123 rue Principale.", "fr"))
        .isEqualTo("J'habite au [ADRESSE].");
  }

  @Test
  void labelsNamesInTheCommentsLanguage() {
    passProfanityThrough();
    when(nameFinder.find("Je suis Marie Tremblay.")).thenReturn(List.of(new NameSpan(8, 22)));
    when(nameFinder.find("I am Marie Tremblay.")).thenReturn(List.of(new NameSpan(5, 19)));

    assertThat(contentService.cleanContent("Je suis Marie Tremblay.", "fr"))
        .isEqualTo("Je suis [NOM].");
    assertThat(contentService.cleanContent("I am Marie Tremblay.", "en")).isEqualTo("I am [NAME].");
  }

  @Test
  void usesFrenchLabelsForAnyCaseOfFrAndEnglishOtherwise() {
    passProfanityThrough();
    String content = "Call 613-555-0199.";

    assertThat(contentService.cleanContent(content, "FR")).isEqualTo("Call [TÉLÉPHONE].");
    assertThat(contentService.cleanContent(content, null)).isEqualTo("Call [PHONE].");
    assertThat(contentService.cleanContent(content, "es")).isEqualTo("Call [PHONE].");
    assertThat(contentService.cleanContent(content)).isEqualTo("Call [PHONE].");
  }

  @Test
  void peelGivesOverlappingSpansOneLabel() {
    String content = "John Smith Jones called.";

    assertThat(
            contentService.cleanNames(
                content, List.of(new NameSpan(5, 16), new NameSpan(0, 10), new NameSpan(5, 10))))
        .isEqualTo("[NAME] called.");
  }

  @Test
  void peelLeavesAnEarlierLabelVisible() {
    assertThat(
            contentService.cleanNames(
                "[EMAIL] Smith wrote.", List.of(new NameSpan(0, 13)), LabelLanguage.ENGLISH))
        .isEqualTo("[EMAIL] [NAME] wrote.");
    assertThat(
            contentService.cleanNames(
                "[CODE POSTAL] Tremblay a écrit.",
                List.of(new NameSpan(0, 22)),
                LabelLanguage.FRENCH))
        .isEqualTo("[CODE POSTAL] [NOM] a écrit.");
  }

  /** BadWords is a mock, so censor returns null unless stubbed. */
  private void passProfanityThrough() {
    when(badWords.censor(anyString())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void peelAllowedMatchIgnoresCaseButNotAccents() {
    when(badWords.getAllowedWords()).thenReturn(Set.of("josé", "rene"));

    assertThat(contentService.cleanNames("JOSÉ René Smith", List.of(new NameSpan(0, 15))))
        .isEqualTo("JOSÉ [NAME]");
  }
}
