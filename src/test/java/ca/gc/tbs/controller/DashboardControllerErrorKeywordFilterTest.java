package ca.gc.tbs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.gc.tbs.domain.Problem;
import ca.gc.tbs.service.DashboardService;
import ca.gc.tbs.service.ErrorKeywordService;
import ca.gc.tbs.service.ProblemDateService;
import ca.gc.tbs.service.UserService;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.datatables.DataTablesInput;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class DashboardControllerErrorKeywordFilterTest {

  private MongoTemplate mongoTemplate;
  private DashboardController controller;
  private MockHttpServletRequest request;

  @BeforeEach
  void setUp() {
    mongoTemplate = mock(MongoTemplate.class);
    ErrorKeywordService errorKeywordService = new ErrorKeywordService();
    errorKeywordService.init();
    controller =
        new DashboardController(
            mock(ProblemDateService.class),
            mock(DashboardService.class),
            mock(UserService.class),
            errorKeywordService,
            mongoTemplate);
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
    givenEmptyAggregation();
    DataTablesInput input = new DataTablesInput();
    input.setLength(10);

    controller.getDashboardData(input, request);

    ArgumentCaptor<Aggregation> aggregations = ArgumentCaptor.forClass(Aggregation.class);
    verify(mongoTemplate, atLeastOnce())
        .aggregate(aggregations.capture(), eq("problem"), eq(Problem.class));
    assertMatchesAnyApostropheStyle(aggregations.getValue().toString());
  }

  @Test
  void exportFilterQueryMatchesAnyApostropheStyle() throws Exception {
    givenEmptyAggregation();

    controller.exportCSV(request, new MockHttpServletResponse());

    ArgumentCaptor<Aggregation> aggregation = ArgumentCaptor.forClass(Aggregation.class);
    verify(mongoTemplate).aggregate(aggregation.capture(), eq("problem"), eq(Problem.class));
    assertMatchesAnyApostropheStyle(aggregation.getValue().toString());
  }

  private void givenEmptyAggregation() {
    when(mongoTemplate.aggregate(any(Aggregation.class), eq("problem"), eq(Problem.class)))
        .thenReturn(new AggregationResults<>(List.of(), new Document()));
    when(mongoTemplate.aggregate(any(Aggregation.class), eq("problem"), eq(Document.class)))
        .thenReturn(new AggregationResults<>(List.of(), new Document()));
  }

  private static void assertMatchesAnyApostropheStyle(String aggregation) {
    var matcher = Pattern.compile("\"pattern\" : \"(.*?)\", \"options\"").matcher(aggregation);
    assertThat(matcher.find()).isTrue();
    Pattern pattern = Pattern.compile(matcher.group(1), Pattern.CASE_INSENSITIVE);
    assertThat(pattern.matcher("I can't load the form").find()).isTrue();
    assertThat(pattern.matcher("I can’t load the form").find()).isTrue();
    assertThat(pattern.matcher("Le site n'accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("Le site n’accepte pas ce format").find()).isTrue();
    assertThat(pattern.matcher("The form loaded quickly").find()).isFalse();
  }
}
