package ca.gc.tbs.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LanguageFilterTest {

  private final LanguageFilter filter = new LanguageFilter();

  @AfterEach
  void tearDown() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void frenchBrowserWithoutLangParamSetsSessionLangToFrench() throws Exception {
    LocaleContextHolder.setLocale(Locale.FRENCH);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertThat(request.getSession().getAttribute("lang")).isEqualTo("fr");
    verify(chain).doFilter(request, response);
  }

  @Test
  void langQueryParamOverridesTheBrowserLanguage() throws Exception {
    LocaleContextHolder.setLocale(Locale.FRENCH);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setParameter("lang", "en");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilter(request, response, chain);

    assertThat(request.getSession().getAttribute("lang")).isEqualTo("en");
  }
}
