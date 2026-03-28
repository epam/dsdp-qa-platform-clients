package platform.qa.email.entities.response;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.email.entities.response.UserMailMessage.Body;
import platform.qa.email.entities.response.UserMailMessage.Header;

class UserMailMessageTest {

  private UserMailMessage userMailMessage;

  @BeforeEach
  void setUp() {
    userMailMessage = new UserMailMessage();
  }

  @Test
  void testUserMailMessageCreation() {
    assertNotNull(userMailMessage);
  }

  @Test
  void testSetAndGetPosixMillis() {
    long posixMillis = System.currentTimeMillis();
    userMailMessage.setPosixMillis(posixMillis);

    assertEquals(posixMillis, userMailMessage.getPosixMillis());
  }

  @Test
  void testSetAndGetDate() {
    String date = "2024-01-15T10:30:00";
    userMailMessage.setDate(date);

    assertEquals(date, userMailMessage.getDate());
  }

  @Test
  void testSetAndGetMailbox() {
    String mailbox = "inbox";
    userMailMessage.setMailbox(mailbox);

    assertEquals(mailbox, userMailMessage.getMailbox());
  }

  @Test
  void testSetAndGetAttachments() {
    List<Object> attachments = Arrays.asList("attachment1.pdf", "attachment2.jpg");
    userMailMessage.setAttachments(attachments);

    assertEquals(attachments, userMailMessage.getAttachments());
    assertEquals(2, userMailMessage.getAttachments().size());
  }

  @Test
  void testSetAndGetSize() {
    int size = 2048;
    userMailMessage.setSize(size);

    assertEquals(size, userMailMessage.getSize());
  }

  @Test
  void testSetAndGetSubject() {
    String subject = "Important Message";
    userMailMessage.setSubject(subject);

    assertEquals(subject, userMailMessage.getSubject());
  }

  @Test
  void testSetAndGetHeader() {
    Header header = new Header();
    header.setSubject(Collections.singletonList("Test Subject"));
    userMailMessage.setHeader(header);

    assertNotNull(userMailMessage.getHeader());
    assertEquals(header, userMailMessage.getHeader());
  }

  @Test
  void testSetAndGetFrom() {
    String from = "sender@example.com";
    userMailMessage.setFrom(from);

    assertEquals(from, userMailMessage.getFrom());
  }

  @Test
  void testSetAndGetId() {
    String id = "message-456";
    userMailMessage.setId(id);

    assertEquals(id, userMailMessage.getId());
  }

  @Test
  void testSetAndGetTo() {
    List<String> to = Arrays.asList("recipient1@example.com", "recipient2@example.com");
    userMailMessage.setTo(to);

    assertEquals(to, userMailMessage.getTo());
    assertEquals(2, userMailMessage.getTo().size());
  }

  @Test
  void testSetAndGetBody() {
    Body body = new Body();
    body.setText("Plain text content");
    body.setHtml("<p>HTML content</p>");
    userMailMessage.setBody(body);

    assertNotNull(userMailMessage.getBody());
    assertEquals(body, userMailMessage.getBody());
  }

  @Test
  void testSetAndGetSeen() {
    userMailMessage.setSeen(true);
    assertTrue(userMailMessage.isSeen());

    userMailMessage.setSeen(false);
    assertFalse(userMailMessage.isSeen());
  }

  @Test
  void testToString() {
    userMailMessage.setSubject("Test Subject");
    userMailMessage.setFrom("test@example.com");

    String toString = userMailMessage.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("UserMailMessage"));
  }

  // Body class tests
  @Test
  void testBodyCreation() {
    Body body = new Body();
    assertNotNull(body);
  }

  @Test
  void testBodySetAndGetHtml() {
    Body body = new Body();
    String html = "<html><body>Test HTML</body></html>";
    body.setHtml(html);

    assertEquals(html, body.getHtml());
  }

  @Test
  void testBodySetAndGetText() {
    Body body = new Body();
    String text = "Plain text content";
    body.setText(text);

    assertEquals(text, body.getText());
  }

  @Test
  void testBodyToString() {
    Body body = new Body();
    body.setHtml("<p>HTML</p>");
    body.setText("Text");

    String toString = body.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("Body"));
  }

  @Test
  void testBodyWithBothHtmlAndText() {
    Body body = new Body();
    body.setHtml("<p>HTML version</p>");
    body.setText("Text version");

    assertEquals("<p>HTML version</p>", body.getHtml());
    assertEquals("Text version", body.getText());
  }

  // Header class tests
  @Test
  void testHeaderCreation() {
    Header header = new Header();
    assertNotNull(header);
  }

  @Test
  void testHeaderSetAndGetDate() {
    Header header = new Header();
    List<String> dates = Collections.singletonList("Mon, 15 Jan 2024 10:30:00 GMT");
    header.setDate(dates);

    assertEquals(dates, header.getDate());
  }

  @Test
  void testHeaderSetAndGetDKimSignature() {
    Header header = new Header();
    List<String> signatures = Collections.singletonList("v=1; a=rsa-sha256; d=example.com");
    header.setDKimSignature(signatures);

    assertEquals(signatures, header.getDKimSignature());
  }

  @Test
  void testHeaderSetAndGetFrom() {
    Header header = new Header();
    List<String> from = Collections.singletonList("sender@example.com");
    header.setFrom(from);

    assertEquals(from, header.getFrom());
  }

  @Test
  void testHeaderSetAndGetMessageId() {
    Header header = new Header();
    List<String> messageId = Collections.singletonList("<message123@example.com>");
    header.setMessageId(messageId);

    assertEquals(messageId, header.getMessageId());
  }

  @Test
  void testHeaderSetAndGetReceived() {
    Header header = new Header();
    List<String> received = Arrays.asList("from mail.example.com", "by mx.example.com");
    header.setReceived(received);

    assertEquals(received, header.getReceived());
    assertEquals(2, header.getReceived().size());
  }

  @Test
  void testHeaderSetAndGetSubject() {
    Header header = new Header();
    List<String> subject = Collections.singletonList("Test Email Subject");
    header.setSubject(subject);

    assertEquals(subject, header.getSubject());
  }

  @Test
  void testHeaderSetAndGetTo() {
    Header header = new Header();
    List<String> to = Arrays.asList("recipient1@example.com", "recipient2@example.com");
    header.setTo(to);

    assertEquals(to, header.getTo());
    assertEquals(2, header.getTo().size());
  }

  @Test
  void testHeaderToString() {
    Header header = new Header();
    header.setSubject(Collections.singletonList("Test Subject"));
    header.setFrom(Collections.singletonList("sender@test.com"));

    String toString = header.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("Header"));
  }

  @Test
  void testCompleteUserMailMessage() {
    // Create complete message with all nested objects
    Body body = new Body();
    body.setHtml("<html><body>HTML Content</body></html>");
    body.setText("Plain text content");

    Header header = new Header();
    header.setSubject(Collections.singletonList("Complete Test"));
    header.setFrom(Collections.singletonList("sender@test.com"));
    header.setTo(Collections.singletonList("recipient@test.com"));
    header.setDate(Collections.singletonList("Mon, 15 Jan 2024 10:30:00 GMT"));
    header.setMessageId(Collections.singletonList("<msg123@test.com>"));

    userMailMessage.setPosixMillis(1705315800000L);
    userMailMessage.setDate("2024-01-15T10:30:00");
    userMailMessage.setMailbox("inbox");
    userMailMessage.setAttachments(Collections.emptyList());
    userMailMessage.setSize(1024);
    userMailMessage.setSubject("Complete Test");
    userMailMessage.setHeader(header);
    userMailMessage.setFrom("sender@test.com");
    userMailMessage.setId("complete-msg-123");
    userMailMessage.setTo(Collections.singletonList("recipient@test.com"));
    userMailMessage.setBody(body);
    userMailMessage.setSeen(true);

    // Verify all fields
    assertEquals(1705315800000L, userMailMessage.getPosixMillis());
    assertEquals("2024-01-15T10:30:00", userMailMessage.getDate());
    assertEquals("inbox", userMailMessage.getMailbox());
    assertEquals(0, userMailMessage.getAttachments().size());
    assertEquals(1024, userMailMessage.getSize());
    assertEquals("Complete Test", userMailMessage.getSubject());
    assertNotNull(userMailMessage.getHeader());
    assertEquals("sender@test.com", userMailMessage.getFrom());
    assertEquals("complete-msg-123", userMailMessage.getId());
    assertEquals(1, userMailMessage.getTo().size());
    assertNotNull(userMailMessage.getBody());
    assertTrue(userMailMessage.isSeen());
  }

  @Test
  void testEmptyAttachmentsList() {
    userMailMessage.setAttachments(Collections.emptyList());

    assertNotNull(userMailMessage.getAttachments());
    assertEquals(0, userMailMessage.getAttachments().size());
  }

  @Test
  void testMultipleAttachments() {
    List<Object> attachments = Arrays.asList("file1.pdf", "file2.jpg", "file3.doc");
    userMailMessage.setAttachments(attachments);

    assertEquals(3, userMailMessage.getAttachments().size());
  }
}
