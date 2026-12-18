package ca.gc.tbs;

import static org.assertj.core.api.Assertions.assertThat;

import ca.gc.tbs.config.CachePreloader;
import ca.gc.tbs.repository.RoleRepository;
import ca.gc.tbs.service.CleanupWords;
import ca.gc.tbs.service.ContentService;
import ca.gc.tbs.service.GlinerNameFinder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;

/**
 * The viewer starts without GLINER_MODEL_PATH because it never creates the name-cleaning beans, and
 * it does not load the cleanup word lists.
 */
@SpringBootTest(
    classes = PageSuccessApplication.class,
    properties = {
      "spring.data.mongodb.uri=mongodb://localhost:1/pagesuccess?serverSelectionTimeoutMS=200",
      "jwt.secret.key=test-only-jwt-secret"
    })
class PageSuccessApplicationTest {

  // Both query MongoDB once startup finishes, and this test has no database
  @MockBean private RoleRepository roleRepository;
  @MockBean private CachePreloader cachePreloader;

  @Autowired private ApplicationContext context;

  @Test
  void startsWithoutTheGlinerModel() {
    assertThat(context.getBeanNamesForType(GlinerNameFinder.class)).isEmpty();
    assertThat(context.getBeanNamesForType(ContentService.class)).isEmpty();
    assertThat(context.getBeanNamesForType(CleanupWords.class)).isEmpty();
  }
}
