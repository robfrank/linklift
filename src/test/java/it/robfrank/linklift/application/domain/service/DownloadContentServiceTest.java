package it.robfrank.linklift.application.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import it.robfrank.linklift.application.domain.event.ContentDownloadCompletedEvent;
import it.robfrank.linklift.application.domain.event.ContentDownloadFailedEvent;
import it.robfrank.linklift.application.domain.event.ContentDownloadStartedEvent;
import it.robfrank.linklift.application.domain.exception.ContentDownloadException;
import it.robfrank.linklift.application.domain.exception.ValidationException;
import it.robfrank.linklift.application.domain.model.Content;
import it.robfrank.linklift.application.domain.model.DownloadStatus;
import it.robfrank.linklift.application.domain.model.Link;
import it.robfrank.linklift.application.domain.model.ReadStatus;
import it.robfrank.linklift.application.port.in.DownloadContentCommand;
import it.robfrank.linklift.application.port.out.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DownloadContentServiceTest {

  @Mock
  private ContentDownloaderPort contentDownloader;

  @Mock
  private SaveContentPort saveContentPort;

  @Mock
  private DomainEventPublisher eventPublisher;

  @Mock
  private ContentExtractorPort contentExtractorPort; // New Mock

  @Mock
  private ContentSummarizerPort contentSummarizerPort; // New Mock

  @Mock
  private LoadLinksPort loadLinksPort;

  @Mock
  private SaveLinkPort saveLinkPort;

  @Mock
  private UpdateLinkPort updateLinkPort;

  @Mock
  private EmbeddingGenerator embeddingGenerator;

  @Mock
  private ExecutorService executorService;

  private DownloadContentService downloadContentService;

  @BeforeEach
  void setUp() {
    downloadContentService = new DownloadContentService(
      contentDownloader,
      saveContentPort,
      eventPublisher,
      contentExtractorPort,
      contentSummarizerPort,
      loadLinksPort,
      saveLinkPort,
      updateLinkPort,
      embeddingGenerator,
      executorService
    );

    // Default mock behavior for new ports
    lenient()
      .when(contentExtractorPort.extractMetadata(any(), any()))
      .thenReturn(new ContentExtractorPort.ExtractedMetadata("Test Title", "Test Desc", "Author", "2023-01-01", "img", "html", "text", List.of()));
    lenient().when(contentSummarizerPort.generateSummary(any(), anyInt())).thenReturn("Test Summary");
    lenient().when(embeddingGenerator.generateEmbedding(any())).thenReturn(List.of(0.1f, 0.2f, 0.3f));
  }

  @Test
  void downloadContentAsync_shouldPublishStartedEvent() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Test</body></html>",
      "Test",
      "text/html",
      1024
    );

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    // Act
    downloadContentService.downloadContentAsync(command);

    // Wait a bit for async processing
    try {
      Thread.sleep(100);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // Assert
    ArgumentCaptor<ContentDownloadStartedEvent> startedEventCaptor = ArgumentCaptor.forClass(ContentDownloadStartedEvent.class);
    verify(eventPublisher, atLeastOnce()).publish(startedEventCaptor.capture());

    ContentDownloadStartedEvent startedEvent = startedEventCaptor.getValue();
    assertThat(startedEvent).isNotNull();
    assertThat(startedEvent.getLinkId()).isEqualTo("link-123");
    assertThat(startedEvent.getUrl()).isEqualTo("https://example.com");
  }

  @Test
  void downloadContentAsync_shouldSaveContentAndPublishCompletedEvent() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Test Content</body></html>",
      "Test Content",
      "text/html",
      2048
    );

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    // Act
    downloadContentService.downloadContentAsync(command);

    // Wait for async processing
    try {
      Thread.sleep(200);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // Assert
    ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
    verify(saveContentPort).saveContent(contentCaptor.capture());

    Content savedContent = contentCaptor.getValue();
    assertThat(savedContent.linkId()).isEqualTo("link-123");
    assertThat(savedContent.htmlContent()).isEqualTo("<html><body>Test Content</body></html>");
    assertThat(savedContent.textContent()).isEqualTo("Test Content");
    assertThat(savedContent.mimeType()).isEqualTo("text/html");
    assertThat(savedContent.contentLength()).isEqualTo(2048);
    assertThat(savedContent.status()).isEqualTo(DownloadStatus.COMPLETED);
    assertThat(savedContent.summary()).isEqualTo("Test Summary");
    assertThat(savedContent.extractedTitle()).isEqualTo("Test Title");
    assertThat(savedContent.embedding()).containsExactly(0.1f, 0.2f, 0.3f);

    verify(saveContentPort).createHasContentEdge(eq("link-123"), eq(savedContent.id()));

    ArgumentCaptor<ContentDownloadCompletedEvent> completedEventCaptor = ArgumentCaptor.forClass(ContentDownloadCompletedEvent.class);
    verify(eventPublisher, atLeastOnce()).publish(completedEventCaptor.capture());

    ContentDownloadCompletedEvent completedEvent = completedEventCaptor.getValue();
    assertThat(completedEvent).isNotNull();
    assertThat(completedEvent.getContent().linkId()).isEqualTo("link-123");
  }

  @Test
  void downloadContentAsync_shouldHandleFailureAndPublishFailedEvent() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.failedFuture(new ContentDownloadException("Download failed")));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    // Act
    downloadContentService.downloadContentAsync(command);

    // Wait for async processing (including retries: 3 attempts with 1s delay each)
    try {
      Thread.sleep(3500);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // Assert
    ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
    verify(saveContentPort).saveContent(contentCaptor.capture());

    Content savedContent = contentCaptor.getValue();
    assertThat(savedContent.linkId()).isEqualTo("link-123");
    assertThat(savedContent.status()).isEqualTo(DownloadStatus.FAILED);

    ArgumentCaptor<ContentDownloadFailedEvent> failedEventCaptor = ArgumentCaptor.forClass(ContentDownloadFailedEvent.class);
    verify(eventPublisher, atLeastOnce()).publish(failedEventCaptor.capture());

    ContentDownloadFailedEvent failedEvent = failedEventCaptor.getValue();
    assertThat(failedEvent).isNotNull();
    assertThat(failedEvent.getLinkId()).isEqualTo("link-123");
    assertThat(failedEvent.getErrorMessage()).contains("Download failed");
  }

  @Test
  void downloadContentAsync_shouldRejectContentExceedingMaxSize() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    // Create content larger than 10MB
    int largeSize = 11 * 1024 * 1024;
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "x".repeat(largeSize),
      "Large content",
      "text/html",
      largeSize
    );

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    // Act
    downloadContentService.downloadContentAsync(command);

    // Wait for async processing
    try {
      Thread.sleep(200);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // Assert
    ArgumentCaptor<ContentDownloadFailedEvent> failedEventCaptor = ArgumentCaptor.forClass(ContentDownloadFailedEvent.class);
    verify(eventPublisher, atLeastOnce()).publish(failedEventCaptor.capture());

    ContentDownloadFailedEvent failedEvent = failedEventCaptor.getValue();
    assertThat(failedEvent).isNotNull();
    assertThat(failedEvent.getErrorMessage()).contains("exceeds maximum limit");
  }

  @Test
  void downloadContentAsync_shouldCompleteWithoutEmbedding_whenEmbeddingGenerationFails() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Test Content</body></html>",
      "Test Content",
      "text/html",
      2048
    );

    ContentExtractorPort.ExtractedMetadata metadata = new ContentExtractorPort.ExtractedMetadata(
      "Title",
      "Desc",
      "Author",
      "2023-01-01",
      "img",
      "<html>test</html>",
      "text",
      List.of()
    );

    doReturn(CompletableFuture.completedFuture(downloadedContent)).when(contentDownloader).downloadContent(anyString());
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(metadata);
    when(embeddingGenerator.generateEmbedding(anyString())).thenThrow(new RuntimeException("Ollama down"));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    // Act
    downloadContentService.downloadContentAsync(command);

    // Wait for async processing
    try {
      Thread.sleep(500);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }

    // Assert
    ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
    verify(saveContentPort).saveContent(contentCaptor.capture());

    Content savedContent = contentCaptor.getValue();
    assertThat(savedContent.status()).isEqualTo(DownloadStatus.COMPLETED);
    assertThat(savedContent.embedding()).isNull(); // Should be null but download still completes

    verify(eventPublisher, atLeastOnce()).publish(any(ContentDownloadCompletedEvent.class));
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenCommandIsNull() {
    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(null))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("command cannot be null");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenLinkIdIsNull() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand(null, "https://example.com");

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("linkId cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenLinkIdIsEmpty() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("", "https://example.com");

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("linkId cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenLinkIdIsBlank() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("   ", "https://example.com");

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("linkId cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenUrlIsNull() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", null);

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("url cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenUrlIsEmpty() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "");

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("url cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void downloadContentAsync_shouldThrowValidationException_whenUrlIsBlank() {
    // Arrange
    DownloadContentCommand command = new DownloadContentCommand("link-123", "   ");

    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.downloadContentAsync(command))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("url cannot be empty");

    verify(contentDownloader, never()).downloadContent(any());
    verify(eventPublisher, never()).publish(any());
  }

  @Test
  void refreshContent_shouldThrowValidationException_whenLinkIdIsNull() {
    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.refreshContent(null))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("linkId cannot be empty");

    verify(loadLinksPort, never()).getLinkById(any());
  }

  @Test
  void refreshContent_shouldThrowValidationException_whenLinkIdIsEmpty() {
    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.refreshContent("")).isInstanceOf(ValidationException.class).hasMessageContaining("linkId cannot be empty");

    verify(loadLinksPort, never()).getLinkById(any());
  }

  @Test
  void refreshContent_shouldThrowValidationException_whenLinkIdIsBlank() {
    // Act & Assert
    assertThatThrownBy(() -> downloadContentService.refreshContent("   "))
      .isInstanceOf(ValidationException.class)
      .hasMessageContaining("linkId cannot be empty");

    verify(loadLinksPort, never()).getLinkById(any());
  }

  @Test
  void t_o2_1_shouldWriteBackExtractedTitleOnInitialAdd() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(
      new ContentExtractorPort.ExtractedMetadata("Extracted Title", "Meta Desc", "Author", "2023-01-01", "img", "main", "metadata text", List.of())
    );

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
    verify(updateLinkPort).updateLink(linkCaptor.capture());
    assertThat(linkCaptor.getValue().title()).isEqualTo("Extracted Title");
    assertThat(linkCaptor.getValue().description()).isEqualTo("Meta Desc");
    assertThat(linkCaptor.getValue().url()).isEqualTo("https://example.com");
  }

  @Test
  void t_o2_1_shouldWriteBackNullTitleWhenExtractionThrows() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenThrow(new RuntimeException("extraction failed"));

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
    verify(updateLinkPort).updateLink(linkCaptor.capture());
    assertThat(linkCaptor.getValue().title()).isNull();
    // With no metadata text, the description falls back to the downloaded text.
    assertThat(linkCaptor.getValue().description()).isEqualTo("Downloaded text");
  }

  @Test
  void t_o2_2_shouldUseMetaDescriptionWhenPresent() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(
      new ContentExtractorPort.ExtractedMetadata("Title", "  Meta description  ", "Author", "2023-01-01", "img", "main", "x".repeat(300), List.of())
    );

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
    verify(updateLinkPort).updateLink(linkCaptor.capture());
    assertThat(linkCaptor.getValue().description()).isEqualTo("  Meta description  ");
  }

  @Test
  void t_o2_2_shouldTruncateMetadataTextContentToFirst200Chars() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    String longText = "a".repeat(250);
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "downloaded fallback",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(
      new ContentExtractorPort.ExtractedMetadata("Title", "   ", "Author", "2023-01-01", "img", "main", longText, List.of())
    );

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
    verify(updateLinkPort).updateLink(linkCaptor.capture());
    assertThat(linkCaptor.getValue().description()).isEqualTo("a".repeat(200));
  }

  @Test
  void t_o2_2_shouldFallBackToDownloadedTextWhenMetadataTextIsBlank() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    String downloadedText = "b".repeat(250);
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      downloadedText,
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(
      new ContentExtractorPort.ExtractedMetadata("Title", null, "Author", "2023-01-01", "img", "main", "   ", List.of())
    );

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
    verify(updateLinkPort).updateLink(linkCaptor.capture());
    assertThat(linkCaptor.getValue().description()).isEqualTo("b".repeat(200));
  }

  @Test
  void t_o2_3_shouldKeepContentOwnExtractedFieldsAndSummary() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);

    downloadContentService.downloadContentAsync(command);

    ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
    verify(saveContentPort).saveContent(contentCaptor.capture());
    Content savedContent = contentCaptor.getValue();
    assertThat(savedContent.extractedTitle()).isEqualTo("Test Title");
    assertThat(savedContent.extractedDescription()).isEqualTo("Test Desc");
    assertThat(savedContent.summary()).isEqualTo("Test Summary");
  }

  @Test
  void t_o2_4_shouldWriteBackEvenWhenExtractedUrlsAreEmpty() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentExtractorPort.extractMetadata(any(), any())).thenReturn(
      new ContentExtractorPort.ExtractedMetadata("Title", "Desc", "Author", "2023-01-01", "img", "main", "text", List.of())
    );

    downloadContentService.downloadContentAsync(command);

    // Empty extracted-URL list: the linksTo step is skipped but metadata is still written back.
    verify(updateLinkPort).updateLink(any(Link.class));
    verify(saveLinkPort, never()).syncLinkConnections(any(Link.class));
  }

  @Test
  void t_o2_6_failedDownloadWritesNothingBack() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.failedFuture(new ContentDownloadException("Download failed")));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    downloadContentService.downloadContentAsync(command);

    await().atMost(6, TimeUnit.SECONDS).untilAsserted(() -> verify(eventPublisher, atLeastOnce()).publish(any(ContentDownloadFailedEvent.class)));
    ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
    verify(saveContentPort).saveContent(contentCaptor.capture());
    assertThat(contentCaptor.getValue().status()).isEqualTo(DownloadStatus.FAILED);
    verify(updateLinkPort, never()).updateLink(any(Link.class));
  }

  @Test
  void t_o3_1_shouldWriteBackAfterContentSavedOnInitialAdd() {
    DownloadContentCommand command = new DownloadContentCommand("link-123", "https://example.com");
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );
    Link existingLink = new Link("link-123", "https://example.com", null, null, LocalDateTime.now(), "text/html", List.of(), ReadStatus.UNREAD, false, false);

    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);

    downloadContentService.downloadContentAsync(command);

    InOrder inOrder = inOrder(saveContentPort, updateLinkPort);
    inOrder.verify(saveContentPort).saveContent(any(Content.class));
    inOrder.verify(updateLinkPort).updateLink(any(Link.class));
  }

  @Test
  void t_o3_1_refreshShouldNeverWriteBackMetadata() {
    Link existingLink = new Link(
      "link-123",
      "https://example.com",
      "Stored Title",
      "Stored Description",
      LocalDateTime.now(),
      "text/html",
      List.of(),
      ReadStatus.UNREAD,
      false,
      false
    );
    ContentDownloaderPort.DownloadedContent downloadedContent = new ContentDownloaderPort.DownloadedContent(
      "<html><body>Text</body></html>",
      "Downloaded text",
      "text/html",
      1024
    );

    when(loadLinksPort.getLinkById("link-123")).thenReturn(existingLink);
    when(contentDownloader.downloadContent("https://example.com")).thenReturn(CompletableFuture.completedFuture(downloadedContent));
    when(saveContentPort.saveContent(any(Content.class))).thenAnswer(invocation -> invocation.getArgument(0));

    downloadContentService.refreshContent("link-123");

    verify(updateLinkPort, never()).updateLink(any(Link.class));
    verify(saveContentPort).saveContent(any(Content.class));
  }
}
