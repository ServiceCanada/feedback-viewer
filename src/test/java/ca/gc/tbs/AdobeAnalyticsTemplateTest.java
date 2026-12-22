package ca.gc.tbs;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletContext;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import nz.net.ultraq.thymeleaf.layoutdialect.LayoutDialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.expression.DefaultWebSecurityExpressionHandler;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.extras.springsecurity6.dialect.SpringSecurityDialect;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class AdobeAnalyticsTemplateTest {

  private static final String STAGING_SRC =
      "https://assets.adobedtm.com/be5dfd287373/0127575cd23a/launch-913b1beddf7a-staging.min.js";
  private static final String PROD_SRC =
      "https://assets.adobedtm.com/be5dfd287373/0127575cd23a/launch-f7c3e6060667.min.js";

  private SpringTemplateEngine engine;
  private StaticWebApplicationContext applicationContext;
  private Map<String, Object> properties;
  private ThymeleafEvaluationContext evaluationContext;

  @BeforeEach
  void setUp() {
    ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/");
    resolver.setSuffix(".html");
    resolver.setTemplateMode(TemplateMode.HTML);
    resolver.setCharacterEncoding("UTF-8");

    ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
    messages.setBasename("messages");
    messages.setDefaultEncoding("UTF-8");
    // The layouts reference #{description}, which has no entry. Don't fail the render on it.
    messages.setUseCodeAsDefaultMessage(true);

    engine = new SpringTemplateEngine();
    engine.setTemplateResolver(resolver);
    engine.setMessageSource(messages);
    engine.addDialect(new LayoutDialect());
    engine.addDialect(new SpringSecurityDialect());

    applicationContext = new StaticWebApplicationContext();
    applicationContext.refresh();
    properties = new HashMap<>();
    applicationContext
        .getEnvironment()
        .getPropertySources()
        .addFirst(new org.springframework.core.env.MapPropertySource("test", properties));
    applicationContext
        .getBeanFactory()
        .registerSingleton(
            "webSecurityExpressionHandler", new DefaultWebSecurityExpressionHandler());
    evaluationContext = new ThymeleafEvaluationContext(applicationContext, null);
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void anonymousEnglishLoginUsesTheStagingContainerAndIntranetMetadata() throws Exception {
    String html = render("login_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH);

    assertThat(html).contains("src=\"" + STAGING_SRC + "\"");
    assertThat(html).doesNotContain(PROD_SRC);
    assertThat(html.indexOf(STAGING_SRC)).isLessThan(html.indexOf("wet-en.js"));
    assertThat(html).contains("name=\"dcterms.language\" content=\"eng\"");
    assertThat(html).contains("name=\"dcterms.creator\" content=\"Digital Transformation Canada\"");
    assertThat(html)
        .contains(
            "name=\"gcaaterms.sitename\" content=\"DTC-TNC_FeedbackViewer-VisualiseurdeRetroaction\"");
    assertThat(html).contains("name=\"dcterms.accessRights\" content=\"3\"");
    assertThat(html).doesNotContain("name=\"dcterms.accessRights\" content=\"1\"");
    assertThat(html).doesNotContain("name=\"dcterms.accessRights\" content=\"2\"");
    assertThat(html).contains("name=\"dcterms.title\" content=\"Feedback Viewer - Sign in\"");
    assertThat(html).doesNotContain("name=\"dcterms.title\" content=\"Feedback Viewer\"");
    assertThat(html).contains("if (window._satellite)");
    assertThat(html).contains("_satellite.pageBottom()");
    assertThat(html.indexOf("pageBottom")).isLessThan(html.lastIndexOf("</body>"));
    assertThat(html).contains("Please sign in");
    assertThat(html).doesNotContain("adobeDataLayer");
    assertThat(html).doesNotContain("data-gc-analytics");
  }

  @Test
  void authenticatedPageStillUsesIntranetAccessRights() throws Exception {
    Authentication user =
        new UsernamePasswordAuthenticationToken(
            "analyst", "pw", AuthorityUtils.createAuthorityList("USER"));
    String html = render("login_en", STAGING_SRC, user, "en", Locale.ENGLISH);

    assertThat(html).contains("name=\"dcterms.accessRights\" content=\"3\"");
    assertThat(html).doesNotContain("name=\"dcterms.accessRights\" content=\"1\"");
    assertThat(html).doesNotContain("name=\"dcterms.accessRights\" content=\"2\"");
  }

  @Test
  void frenchLoginUsesFrenchMetadataAndTheFrenchLayout() throws Exception {
    String html = render("login_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH);

    assertThat(html).contains("src=\"" + STAGING_SRC + "\"");
    assertThat(html.indexOf(STAGING_SRC)).isLessThan(html.indexOf("wet-fr.js"));
    assertThat(html)
        .contains("name=\"dcterms.title\" content=\"Visualiseur de rétroaction - Connexion\"");
    assertThat(html).contains("name=\"dcterms.language\" content=\"fra\"");
    assertThat(html)
        .contains("name=\"dcterms.creator\" content=\"Transformation numérique Canada\"");
    assertThat(html)
        .contains(
            "name=\"gcaaterms.sitename\" content=\"TNC-DTC_VisualiseurdeRetroaction-FeedbackViewer\"");
    assertThat(html).contains("Veuillez vous connecter");
    assertThat(html).contains("name=\"dcterms.accessRights\" content=\"3\"");
  }

  @Test
  void pagesUseTheirManualAnalyticsTitles() throws Exception {
    assertThat(render("signup_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"Feedback Viewer - Sign up\"");
    assertThat(render("signup_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Visualiseur de rétroaction - Inscription\"");
    assertThat(render("success_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"Feedback Viewer - Success\"");
    assertThat(render("success_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Visualiseur de rétroaction - Succès\"");
    assertThat(render("error_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"Feedback Viewer - Error\"");
    assertThat(render("error_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Visualiseur de rétroaction - Erreur\"");
    assertThat(render("users_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"Feedback Viewer - User management\"");
    assertThat(render("users_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains(
            "name=\"dcterms.title\" content=\"Visualiseur de rétroaction - Gestion des utilisateurs\"");
    assertThat(render("pageFeedback_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"GC Feedback\"");
    assertThat(render("pageFeedback_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Rétroaction GC\"");
    assertThat(render("pageFeedbackDashboard_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"GC Feedback - Dashboard\"");
    assertThat(render("pageFeedbackDashboard_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Rétroaction GC - Tableau de bord\"");
    assertThat(render("topTaskSurvey_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"GC Task Success Survey\"");
    assertThat(render("topTaskSurvey_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Sondage sur la réussite des tâches\"");
    assertThat(render("keywords_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("name=\"dcterms.title\" content=\"Keywords Management\"");
    assertThat(render("keywords_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("name=\"dcterms.title\" content=\"Gestion des mots-clés\"");
  }

  @Test
  void exportPagesLoadTheDownloadTracker() throws Exception {
    assertThat(render("pageFeedback_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("/js/adobe-download.js");
    assertThat(render("pageFeedback_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("/js/adobe-download.js");
    assertThat(render("pageFeedbackDashboard_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("/js/adobe-download.js");
    assertThat(render("pageFeedbackDashboard_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("/js/adobe-download.js");
    assertThat(render("topTaskSurvey_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("/js/adobe-download.js");
    assertThat(render("topTaskSurvey_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("/js/adobe-download.js");
    assertThat(render("keywords_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .contains("/js/adobe-download.js");
    assertThat(render("keywords_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH))
        .contains("/js/adobe-download.js");
    assertThat(render("login_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH))
        .doesNotContain("/js/adobe-download.js");
  }

  @Test
  void wideLayoutsCarryTheSameSnippet() throws Exception {
    String english = render("wide_en", STAGING_SRC, anonymous(), "en", Locale.ENGLISH);
    String french = render("wide_fr", STAGING_SRC, anonymous(), "fr", Locale.FRENCH);

    assertThat(english).contains(STAGING_SRC).contains("name=\"dcterms.language\" content=\"eng\"");
    assertThat(french).contains(STAGING_SRC).contains("name=\"dcterms.language\" content=\"fra\"");
    assertThat(english).doesNotContain(PROD_SRC);
    assertThat(french).doesNotContain(PROD_SRC);
  }

  @Test
  void blankContainerRendersNoAnalytics() throws Exception {
    String html = render("login_en", null, anonymous(), "en", Locale.ENGLISH);

    assertThat(html).doesNotContain("adobedtm");
    assertThat(html).doesNotContain("dcterms.");
    assertThat(html).doesNotContain("gcaaterms.sitename");
    assertThat(html).doesNotContain("pageBottom");
    assertThat(html).contains("Please sign in");
  }

  @Test
  void onlyTheProdProfileLoadsAdobeAnalytics() throws Exception {
    String local = read("application-local.properties");
    String prod = read("application-prod.properties");

    assertThat(local).contains("adobe.analytics.launch-src=");
    assertThat(local).doesNotContain("assets.adobedtm.com");
    assertThat(prod).contains(STAGING_SRC);
    assertThat(prod).doesNotContain(PROD_SRC);
  }

  private String render(
      String template,
      String launchSrc,
      Authentication authentication,
      String lang,
      Locale locale) {
    if (launchSrc == null) {
      properties.remove("adobe.analytics.launch-src");
    } else {
      properties.put("adobe.analytics.launch-src", launchSrc);
    }
    SecurityContextHolder.getContext().setAuthentication(authentication);

    ServletContext servletContext = new MockServletContext();
    servletContext.setAttribute(
        WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, applicationContext);
    MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
    request.getSession().setAttribute("lang", lang);
    request.getSession().setAttribute("altLang", "en".equals(lang) ? "fr" : "en");
    request.getSession().setAttribute("altLangText", "en".equals(lang) ? "Français" : "English");
    request
        .getSession()
        .setAttribute("langUrl", "/login?lang=" + ("en".equals(lang) ? "fr" : "en"));

    JakartaServletWebApplication application =
        JakartaServletWebApplication.buildApplication(servletContext);
    WebContext context =
        new WebContext(application.buildExchange(request, new MockHttpServletResponse()), locale);
    context.setVariable(
        ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
        evaluationContext);
    context.setVariable("institutions", List.of());
    context.setVariable("successMessage", "ok");
    context.setVariable("errorMessage", "failed");
    context.setVariable("data", "");
    context.setVariable("earliestDate", "");
    context.setVariable("latestDate", "");
    context.setVariable("_csrf", new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "token"));
    return engine.process(template, context);
  }

  private static Authentication anonymous() {
    return new AnonymousAuthenticationToken(
        "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
  }

  private static String read(String classpathFile) throws Exception {
    return new String(new ClassPathResource(classpathFile).getInputStream().readAllBytes());
  }
}
