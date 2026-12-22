package ca.gc.tbs.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SessionLangLocaleResolverTest {

  private final SessionLangLocaleResolver resolver = new SessionLangLocaleResolver();

  @Test
  void frenchSessionLangUsesFrenchLocaleEvenWhenTheRequestLocaleIsEnglish() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addPreferredLocale(Locale.ENGLISH);
    request.getSession().setAttribute("lang", "fr");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.CANADA_FRENCH);
  }

  @Test
  void englishSessionLangUsesEnglishLocale() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession().setAttribute("lang", "en");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.CANADA);
  }

  @Test
  void missingSessionLangDefaultsToEnglish() {
    MockHttpServletRequest request = new MockHttpServletRequest();

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.CANADA);
  }

  @Test
  void setLocaleWritesSessionLang() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    resolver.setLocale(request, response, Locale.FRENCH);

    assertThat(request.getSession().getAttribute("lang")).isEqualTo("fr");
    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.CANADA_FRENCH);
  }
}
