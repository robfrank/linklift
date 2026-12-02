package it.robfrank.linklift.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.javalin.Javalin;
import io.javalin.testtools.Response;
import it.robfrank.linklift.adapter.in.web.error.GlobalExceptionHandler;
import it.robfrank.linklift.application.domain.model.Link;
import it.robfrank.linklift.application.domain.model.ReadStatus;
import it.robfrank.linklift.application.port.in.NewLinkCommand;
import it.robfrank.linklift.application.port.in.NewLinkUseCase;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class LinksControllerTest {

  private NewLinkUseCase newLinkUseCase;
  private LinksController linksController;

  @BeforeEach
  void setUp() {
    newLinkUseCase = Mockito.mock(NewLinkUseCase.class);
    linksController = new LinksController(newLinkUseCase);
  }

  @Test
  void t_o1_1_legacyLinksControllerBuildsUrlOnlyCommand() {
    when(newLinkUseCase.newLink(any(NewLinkCommand.class))).thenReturn(
      new Link("123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false)
    );

    Javalin app = Javalin.create(cfg -> {
      GlobalExceptionHandler.configure(cfg.routes);
      cfg.routes.put("/link", linksController::processLink);
    });

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put(
        "/link",
        """
        {"url":"https://example.com","userId":"user-123"}
        """
      );
      assertThat(response.code()).isEqualTo(201);

      ArgumentCaptor<NewLinkCommand> commandCaptor = ArgumentCaptor.forClass(NewLinkCommand.class);
      verify(newLinkUseCase).newLink(commandCaptor.capture());
      assertThat(commandCaptor.getValue().url()).isEqualTo("https://example.com");
      assertThat(commandCaptor.getValue().userId()).isEqualTo("user-123");
      assertThat(NewLinkCommand.class.getRecordComponents()).hasSize(2);
    });
  }
}
