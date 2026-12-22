package ca.gc.tbs.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Resolves the Spring locale from {@code session.lang}, which {@code LanguageFilter} already uses
 * to pick the English or French layout. Without this, a French page can still render English {@code
 * #{...}} messages, including the Adobe Analytics creator and site name.
 */
public class SessionLangLocaleResolver implements LocaleResolver {

  static final Locale ENGLISH = Locale.CANADA;
  static final Locale FRENCH = Locale.CANADA_FRENCH;

  @Override
  public Locale resolveLocale(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null && "fr".equals(session.getAttribute("lang"))) {
      return FRENCH;
    }
    return ENGLISH;
  }

  @Override
  public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
    if (locale == null) {
      return;
    }
    request.getSession().setAttribute("lang", "fr".equals(locale.getLanguage()) ? "fr" : "en");
  }
}
