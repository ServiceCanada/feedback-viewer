package ca.gc.tbs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.gc.tbs.domain.Problem;
import ca.gc.tbs.repository.ProblemRepository;
import ca.gc.tbs.security.JWTUtil;
import ca.gc.tbs.service.ErrorKeywordService;
import ca.gc.tbs.service.ProblemCacheService;
import ca.gc.tbs.service.ProblemDateService;
import ca.gc.tbs.service.UserService;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.datatables.DataTablesInput;
import org.springframework.data.mongodb.datatables.DataTablesOutput;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class ProblemControllerErrorKeywordFilterTest {

  private MongoTemplate mongoTemplate;
  private ProblemRepository problemRepository;
  private ProblemController controller;
  private MockHttpServletRequest request;

  @BeforeEach
  void setUp() {
    mongoTemplate = mock(MongoTemplate.class);
    problemRepository = mock(ProblemRepository.class);
    ErrorKeywordService errorKeywordService = new ErrorKeywordService();
    errorKeywordService.init();
    controller =
        new ProblemController(
            problemRepository,
            mock(ProblemDateService.class),
            errorKeywordService,
            mock(UserService.class),
            mock(ProblemCacheService.class),
            mongoTemplate,
            mock(JWTUtil.class));
    request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("lang", "en");
    request.setSession(session);
    request.setParameter("startDate", "2026-07-01");
    request.setParameter("endDate", "2026-09-30");
    request.setParameter("error_keyword", "true");
  }

  @Test
  void tableFilterQueryMatchesAnyApostropheStyle() {
    when(problemRepository.findAll(any(DataTablesInput.class), any(Criteria.class), anyLong()))
        .thenReturn(new DataTablesOutput<>());

    controller.list(new DataTablesInput(), request);

    ArgumentCaptor<Criteria> criteria = ArgumentCaptor.forClass(Criteria.class);
    verify(problemRepository).findAll(any(DataTablesInput.class), criteria.capture(), anyLong());
    assertMatchesAnyApostropheStyle(criteria.getValue().getCriteriaObject());
  }

  @Test
  void exportFilterQueriesMatchAnyApostropheStyle() throws Exception {
    when(mongoTemplate.stream(any(Query.class), eq(Problem.class))).thenReturn(Stream.empty());
    controller.exportExcel(request, new MockHttpServletResponse());
    when(mongoTemplate.stream(any(Query.class), eq(Problem.class))).thenReturn(Stream.empty());
    controller.exportCSV(request, new MockHttpServletResponse());

    ArgumentCaptor<Query> queries = ArgumentCaptor.forClass(Query.class);
    verify(mongoTemplate, times(2)).stream(queries.capture(), eq(Problem.class));
    for (Query query : queries.getAllValues()) {
      assertMatchesAnyApostropheStyle(query.getQueryObject());
    }
  }

  private static void assertMatchesAnyApostropheStyle(Document query) {
    String regex = problemDetailsRegex(query);
    assertThat(regex).isNotBlank();
    Pattern pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    assertThat(pattern.matcher("I can't load the form").find()).isTrue();
    assertThat(pattern.matcher("I can’t load the form").find()).isTrue();
    assertThat(pattern.matcher("Le site n'accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("Le site n’accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("The form loaded quickly").find()).isFalse();
  }

  private static String problemDetailsRegex(Object node) {
    if (node instanceof Document document) {
      Object details = document.get("problemDetails");
      if (details instanceof Pattern pattern) {
        return pattern.pattern();
      }
      if (details instanceof Document regex && regex.get("$regex") != null) {
        return regex.get("$regex").toString();
      }
      for (Object value : document.values()) {
        String found = problemDetailsRegex(value);
        if (found != null) {
          return found;
        }
      }
    } else if (node instanceof List<?> list) {
      for (Object value : list) {
        String found = problemDetailsRegex(value);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }
}
