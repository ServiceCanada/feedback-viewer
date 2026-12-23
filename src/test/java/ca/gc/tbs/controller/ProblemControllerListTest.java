package ca.gc.tbs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.gc.tbs.domain.Problem;
import ca.gc.tbs.repository.ProblemRepository;
import ca.gc.tbs.security.JWTUtil;
import ca.gc.tbs.service.ErrorKeywordService;
import ca.gc.tbs.service.ProblemCacheService;
import ca.gc.tbs.service.ProblemDateService;
import ca.gc.tbs.service.UserService;
import ca.gc.tbs.util.PersonalInfoFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.datatables.DataTablesInput;
import org.springframework.data.mongodb.datatables.DataTablesOutput;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

class ProblemControllerListTest {

  private ProblemRepository problemRepository;
  private ProblemCacheService problemCacheService;
  private ProblemController controller;

  @BeforeEach
  void setUp() {
    problemRepository = mock(ProblemRepository.class);
    problemCacheService = mock(ProblemCacheService.class);
    when(problemRepository.findAll(any(DataTablesInput.class), any(Criteria.class), anyLong()))
        .thenReturn(new DataTablesOutput<>());
    when(problemCacheService.getProcessedProblems())
        .thenReturn(List.of(new Problem(), new Problem()));
    controller =
        new ProblemController(
            problemRepository,
            mock(ProblemDateService.class),
            mock(ErrorKeywordService.class),
            mock(UserService.class),
            problemCacheService,
            mock(MongoTemplate.class),
            mock(JWTUtil.class));
  }

  @Test
  void defaultListHasNoPersonalInfoRegexAndUsesTheCachedCount() {
    Document query = tableQuery(request(null));

    assertThat(problemDetailsValues(query)).isEmpty();
    verify(problemRepository).findAll(any(DataTablesInput.class), any(Criteria.class), eq(2L));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"unknown", "WITH"})
  void unknownOrEmptyPersonalInfoLeavesTheListUnfiltered(String personalInfo) {
    Document query = tableQuery(request(personalInfo));

    assertThat(problemDetailsValues(query)).isEmpty();
    verify(problemRepository).findAll(any(DataTablesInput.class), any(Criteria.class), eq(2L));
  }

  @ParameterizedTest
  @CsvSource({"with", "without", "name"})
  void personalInfoAddsTheHelperCriterionAndSkipsTheCachedCount(String personalInfo) {
    Document query = tableQuery(request(personalInfo));

    String expected =
        describeProblemDetails(
            PersonalInfoFilter.criteria(personalInfo).getCriteriaObject().get("problemDetails"));
    assertThat(problemDetailsValues(query))
        .extracting(ProblemControllerListTest::describeProblemDetails)
        .containsExactly(expected);
    verify(problemRepository).findAll(any(DataTablesInput.class), any(Criteria.class), eq(-1L));
  }

  @Test
  void commentsSearchAndPersonalInfoBothStayOnProblemDetails() {
    MockHttpServletRequest request = request("name");
    request.setParameter("comments", "passport");

    Document query = tableQuery(request);

    String nameCriterion =
        describeProblemDetails(
            PersonalInfoFilter.criteria("name").getCriteriaObject().get("problemDetails"));
    List<Object> details = problemDetailsValues(query);
    assertThat(details).hasSize(2);
    assertThat(describeProblemDetails(details.get(1))).isEqualTo(nameCriterion);
  }

  private Document tableQuery(MockHttpServletRequest request) {
    controller.list(new DataTablesInput(), request);
    ArgumentCaptor<Criteria> criteria = ArgumentCaptor.forClass(Criteria.class);
    verify(problemRepository).findAll(any(DataTablesInput.class), criteria.capture(), anyLong());
    return criteria.getValue().getCriteriaObject();
  }

  private static MockHttpServletRequest request(String personalInfo) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("lang", "en");
    request.setSession(session);
    if (personalInfo != null) {
      request.setParameter("personal_info", personalInfo);
    }
    return request;
  }

  private static List<Object> problemDetailsValues(Document query) {
    List<Object> found = new ArrayList<>();
    collectProblemDetails(query, found);
    return found;
  }

  private static void collectProblemDetails(Object node, List<Object> found) {
    if (node instanceof Document document) {
      if (document.containsKey("problemDetails")) {
        found.add(document.get("problemDetails"));
      }
      for (Object value : document.values()) {
        collectProblemDetails(value, found);
      }
    } else if (node instanceof List<?> list) {
      for (Object item : list) {
        collectProblemDetails(item, found);
      }
    }
  }

  private static String describeProblemDetails(Object value) {
    if (value instanceof Document document && document.containsKey("$not")) {
      return "not:" + regexFrom(document.get("$not"));
    }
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
