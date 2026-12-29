package it.robfrank.linklift.adapter.in.web;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.javalin.Javalin;
import io.javalin.testtools.Response;
import it.robfrank.linklift.adapter.in.web.error.GlobalExceptionHandler;
import it.robfrank.linklift.application.domain.exception.LinkAlreadyExistsException;
import it.robfrank.linklift.application.domain.model.Link;
import it.robfrank.linklift.application.domain.model.ReadStatus;
import it.robfrank.linklift.application.domain.model.SecurityContext;
import it.robfrank.linklift.application.port.in.NewLinkCommand;
import it.robfrank.linklift.application.port.in.NewLinkUseCase;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class NewLinkControllerTest {

  private NewLinkUseCase newLinkUseCase;
  private NewLinkController newLinkController;

  @BeforeEach
  void setUp() {
    newLinkUseCase = Mockito.mock(NewLinkUseCase.class);
    newLinkController = new NewLinkController(newLinkUseCase);
  }

  @Test
  void processLink_shouldReturn201_whenLinkIsValid() {
    when(newLinkUseCase.newLink(any(NewLinkCommand.class))).thenReturn(
      new Link("123456", "http://www.google.com", "Google", "Search engine", LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false)
    );

    Javalin app = Javalin.create(cfg -> {
      // Configure exception handlers
      GlobalExceptionHandler.configure(cfg.routes);
      cfg.routes.put("/link", newLinkController::processLink);
    });

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put(
        "/link",
        """
        {"url":"http://www.google.com",
        "title":"Google",
        "description":"Search engine"}
        """
      );
      assertThat(response.code()).isEqualTo(201);

      assertThatJson(response.body().string()).and(
        json -> json.node("link").isObject().containsKey("id").containsKey("extractedAt").containsKey("contentType").containsKey("url"),
        json -> json.node("status").isString().isEqualTo("Link received")
      );
    });
  }

  @Test
  void t_o1_1_shouldDropTitleAndDescriptionAndCommandCarriesOnlyUrlAndUserId() {
    when(newLinkUseCase.newLink(any(NewLinkCommand.class))).thenReturn(
      new Link("123456", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false)
    );

    Javalin app = Javalin.create(cfg -> {
      GlobalExceptionHandler.configure(cfg.routes);
      cfg.routes.before(ctx -> {
        var securityContext = new SecurityContext(
          "user-123",
          "testuser",
          "test@example.com",
          List.of(),
          true,
          LocalDateTime.now(),
          "127.0.0.1",
          "test-agent"
        );
        it.robfrank.linklift.adapter.in.web.security.SecurityContext.setSecurityContext(ctx, securityContext);
      });
      cfg.routes.put("/link", newLinkController::processLink);
    });

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put(
        "/link",
        """
        {"url":"https://example.com",
        "title":"Ignored",
        "description":"Ignored"}
        """
      );
      assertThat(response.code()).isEqualTo(201);
      assertThatJson(response.body().string()).and(
        json -> json.node("link").isObject(),
        json -> json.node("status").isString().isEqualTo("Link received"),
        json -> json.node("link.url").isEqualTo("https://example.com"),
        json -> json.node("link.title").isNull(),
        json -> json.node("link.description").isNull()
      );

      ArgumentCaptor<NewLinkCommand> commandCaptor = ArgumentCaptor.forClass(NewLinkCommand.class);
      verify(newLinkUseCase).newLink(commandCaptor.capture());
      NewLinkCommand captured = commandCaptor.getValue();
      assertThat(captured.url()).isEqualTo("https://example.com");
      assertThat(captured.userId()).isEqualTo("user-123");
      // The command carries no title or description at all.
      assertThat(NewLinkCommand.class.getRecordComponents()).hasSize(2);
    });
  }

  @Test
  void t_o1_4_shouldReturn400_whenUrlIsInvalid() {
    Javalin app = Javalin.create(cfg -> {
      // Configure exception handlers
      GlobalExceptionHandler.configure(cfg.routes);
      cfg.routes.put("/link", newLinkController::processLink);
    });

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put(
        "/link",
        """
        {"url":""
        }
        """
      );
      assertThat(response.code()).isEqualTo(400);
      String body = response.body().string();
      assertThatJson(body).node("REQUEST_BODY").isArray().element(0).node("message").isEqualTo("Url cannot be empty");
    });
  }

  @Test
  void t_o1_4_shouldReturn409_whenLinkAlreadyExists() {
    when(newLinkUseCase.newLink(any(NewLinkCommand.class))).thenThrow(new LinkAlreadyExistsException("http://www.google.com"));

    Javalin app = Javalin.create(cfg -> {
      // Configure exception handlers
      GlobalExceptionHandler.configure(cfg.routes);
      cfg.routes.put("/link", newLinkController::processLink);
    });

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put(
        "/link",
        """
        {"url":"http://www.google.com",
        "title":"Google",
        "description":"Search engine"}
        """
      );
      assertThat(response.code()).isEqualTo(409);
      String body = response.body().string();

      assertThatJson(body).and(
        json -> json.node("status").isEqualTo(409),
        json -> json.node("code").isEqualTo(2001),
        json -> json.node("message").isString().contains("http://www.google.com")
      );
    });
  }
}
