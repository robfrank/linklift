package it.robfrank.linklift.integration;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;

import io.javalin.Javalin;
import io.javalin.testtools.Response;
import it.robfrank.linklift.adapter.in.web.LoopbackJavalin;
import it.robfrank.linklift.adapter.in.web.NewLinkController;
import it.robfrank.linklift.adapter.out.event.SimpleEventPublisher;
import it.robfrank.linklift.adapter.out.persistence.ArcadeLinkRepository;
import it.robfrank.linklift.adapter.out.persistence.ArcadeUserRepository;
import it.robfrank.linklift.adapter.out.persistence.LinkMapper;
import it.robfrank.linklift.adapter.out.persistence.LinkPersistenceAdapter;
import it.robfrank.linklift.adapter.out.persistence.UserMapper;
import it.robfrank.linklift.adapter.out.persistence.UserPersistenceAdapter;
import it.robfrank.linklift.adapter.out.persistence.UserRolePersistenceAdapter;
import it.robfrank.linklift.adapter.out.security.BCryptPasswordSecurityAdapter;
import it.robfrank.linklift.adapter.out.security.JwtTokenAdapter;
import it.robfrank.linklift.application.domain.event.LinkCreatedEvent;
import it.robfrank.linklift.application.domain.model.User;
import it.robfrank.linklift.application.domain.service.AuthorizationService;
import it.robfrank.linklift.application.domain.service.CreateUserService;
import it.robfrank.linklift.application.domain.service.NewLinkService;
import it.robfrank.linklift.application.port.in.CreateUserCommand;
import it.robfrank.linklift.config.WebBuilder;
import it.robfrank.linklift.testcontainers.ArcadeDbTestBase;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end test for the add-link API: real ArcadeDB via Testcontainers, real
 * authentication/authorization, real service and persistence, real Javalin routes.
 * Only the content-download side effect is stubbed (no Ollama or outbound HTTP).
 */
@Testcontainers
class CreateLinkIntegrationTest extends ArcadeDbTestBase {

  private static final String JWT_SECRET = "integration-test-jwt-secret-at-least-32-characters-long";

  @Test
  void addLink_shouldReturn201AndPersistLink() {
    var eventPublisher = new SimpleEventPublisher();
    AtomicReference<LinkCreatedEvent> createdEvent = new AtomicReference<>();
    eventPublisher.subscribe(LinkCreatedEvent.class, createdEvent::set);

    var userRepository = new ArcadeUserRepository(database, new UserMapper());
    var userPersistenceAdapter = new UserPersistenceAdapter(userRepository);
    var passwordSecurityAdapter = new BCryptPasswordSecurityAdapter();
    var createUserService = new CreateUserService(userPersistenceAdapter, userPersistenceAdapter, passwordSecurityAdapter, eventPublisher);

    User user = createUserService.createUser(new CreateUserCommand("addlinkuser", "addlink@example.com", "StrongPassword123!", "Add", "Link"));

    var jwtTokenAdapter = new JwtTokenAdapter(JWT_SECRET);
    String accessToken = jwtTokenAdapter.generateAccessToken(user, LocalDateTime.now().plusHours(1));
    var authorizationService = new AuthorizationService(jwtTokenAdapter, userPersistenceAdapter, new UserRolePersistenceAdapter());

    var linkRepository = new ArcadeLinkRepository(database, new LinkMapper());
    var linkPersistenceAdapter = new LinkPersistenceAdapter(linkRepository);
    var newLinkController = new NewLinkController(new NewLinkService(linkPersistenceAdapter, eventPublisher));

    Javalin app = new WebBuilder().withFrontend(Optional.empty()).withAuthorizationService(authorizationService).withLinkController(newLinkController).build();

    // The payload that failed in production: title and description default to the URL.
    String url = "https://www.ilpost.it/2026/11/28/governo-aumento-stipendio-magistrati-meloni-non-firma-decreto-nordio-rate/?homepagePosition=0";
    String body =
      """
      {"url":"%s","title":"%s","description":"%s"}
      """.formatted(url, url, url);

    LoopbackJavalin.test(app, (server, client) -> {
      Response response = client.put("/api/v1/link", body, builder -> builder.header("Authorization", "Bearer " + accessToken));

      assertThat(response.code()).isEqualTo(201);
      assertThatJson(response.body().string()).node("link.url").isEqualTo(url);
      assertThat(createdEvent.get()).isNotNull();
      assertThat(linkPersistenceAdapter.findLinkByUrl(url)).isPresent();
    });
  }
}
