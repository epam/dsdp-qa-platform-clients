package platform.qa.email.entities.response;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserMailTest {

  private UserMail userMail;

  @BeforeEach
  void setUp() {
    userMail = new UserMail();
  }

  @Test
  void testUserMailCreation() {
    assertNotNull(userMail);
  }

  @Test
  void testSetAndGetPosixMillis() {
    long posixMillis = System.currentTimeMillis();
    userMail.setPosixMillis(posixMillis);

    assertEquals(posixMillis, userMail.getPosixMillis());
  }

  @Test
  void testSetAndGetDate() {
    Date date = new Date();
    userMail.setDate(date);

    assertEquals(date, userMail.getDate());
  }

  @Test
  void testSetAndGetMailbox() {
    String mailbox = "inbox";
    userMail.setMailbox(mailbox);

    assertEquals(mailbox, userMail.getMailbox());
  }

  @Test
  void testSetAndGetSize() {
    int size = 1024;
    userMail.setSize(size);

    assertEquals(size, userMail.getSize());
  }

  @Test
  void testSetAndGetSubject() {
    String subject = "Test Subject";
    userMail.setSubject(subject);

    assertEquals(subject, userMail.getSubject());
  }

  @Test
  void testSetAndGetFrom() {
    String from = "sender@example.com";
    userMail.setFrom(from);

    assertEquals(from, userMail.getFrom());
  }

  @Test
  void testSetAndGetId() {
    String id = "mail-123";
    userMail.setId(id);

    assertEquals(id, userMail.getId());
  }

  @Test
  void testSetAndGetTo() {
    List<String> to = Arrays.asList("recipient1@example.com", "recipient2@example.com");
    userMail.setTo(to);

    assertEquals(to, userMail.getTo());
    assertEquals(2, userMail.getTo().size());
  }

  @Test
  void testSetAndGetSeen() {
    userMail.setSeen(true);
    assertTrue(userMail.isSeen());

    userMail.setSeen(false);
    assertFalse(userMail.isSeen());
  }

  @Test
  void testChainedSetters() {
    Date date = new Date();
    UserMail chainedMail =
        new UserMail()
            .setPosixMillis(123456789L)
            .setDate(date)
            .setMailbox("inbox")
            .setSize(512)
            .setSubject("Chained Test")
            .setFrom("sender@test.com")
            .setId("chain-123")
            .setTo(Collections.singletonList("recipient@test.com"))
            .setSeen(true);

    assertEquals(123456789L, chainedMail.getPosixMillis());
    assertEquals(date, chainedMail.getDate());
    assertEquals("inbox", chainedMail.getMailbox());
    assertEquals(512, chainedMail.getSize());
    assertEquals("Chained Test", chainedMail.getSubject());
    assertEquals("sender@test.com", chainedMail.getFrom());
    assertEquals("chain-123", chainedMail.getId());
    assertEquals(1, chainedMail.getTo().size());
    assertTrue(chainedMail.isSeen());
  }

  @Test
  void testCompareTo() {
    Date earlierDate = new Date(1000000000L);
    Date laterDate = new Date(2000000000L);

    UserMail mail1 = new UserMail().setDate(earlierDate);
    UserMail mail2 = new UserMail().setDate(laterDate);

    assertTrue(mail1.compareTo(mail2) < 0, "Earlier mail should come before later mail");
    assertTrue(mail2.compareTo(mail1) > 0, "Later mail should come after earlier mail");
    assertEquals(0, mail1.compareTo(mail1), "Same mail should be equal");
  }

  @Test
  void testCompareToWithSameDate() {
    Date date = new Date();
    UserMail mail1 = new UserMail().setDate(date);
    UserMail mail2 = new UserMail().setDate(new Date(date.getTime()));

    assertEquals(0, mail1.compareTo(mail2), "Mails with same date should be equal");
  }

  @Test
  void testEqualsWithSameObject() {
    assertTrue(userMail.equals(userMail));
  }

  @Test
  void testEqualsWithNull() {
    assertFalse(userMail.equals(null));
  }

  @Test
  void testEqualsWithDifferentClass() {
    assertFalse(userMail.equals("Not a UserMail object"));
  }

  @Test
  void testEqualsWithSameDate() {
    Date date = new Date();
    UserMail mail1 = new UserMail().setDate(date);
    UserMail mail2 = new UserMail().setDate(new Date(date.getTime()));

    assertTrue(mail1.equals(mail2));
  }

  @Test
  void testEqualsWithDifferentDate() {
    Date date1 = new Date(1000000000L);
    Date date2 = new Date(2000000000L);

    UserMail mail1 = new UserMail().setDate(date1);
    UserMail mail2 = new UserMail().setDate(date2);

    assertFalse(mail1.equals(mail2));
  }

  @Test
  void testEqualsWithBothNullDates() {
    UserMail mail1 = new UserMail();
    UserMail mail2 = new UserMail();

    assertTrue(mail1.equals(mail2), "Both mails with null dates should be equal");
  }

  @Test
  void testHashCodeConsistency() {
    Date date = new Date();
    userMail.setDate(date);

    int hashCode1 = userMail.hashCode();
    int hashCode2 = userMail.hashCode();

    assertEquals(hashCode1, hashCode2, "Hash code should be consistent");
  }

  @Test
  void testHashCodeWithSameDate() {
    Date date = new Date();
    UserMail mail1 = new UserMail().setDate(date);
    UserMail mail2 = new UserMail().setDate(new Date(date.getTime()));

    assertEquals(mail1.hashCode(), mail2.hashCode(), "Same dates should produce same hash code");
  }

  @Test
  void testHashCodeWithNullDate() {
    UserMail mail1 = new UserMail();
    UserMail mail2 = new UserMail();

    assertEquals(mail1.hashCode(), mail2.hashCode(), "Null dates should produce same hash code");
  }

  @Test
  void testToString() {
    Date date = new Date();
    userMail
        .setPosixMillis(123456789L)
        .setDate(date)
        .setMailbox("inbox")
        .setSize(512)
        .setSubject("Test Subject")
        .setFrom("sender@test.com")
        .setId("test-123")
        .setTo(Collections.singletonList("recipient@test.com"))
        .setSeen(true);

    String toString = userMail.toString();

    assertNotNull(toString);
    assertTrue(toString.contains("UserMail"));
  }

  @Test
  void testEmptyToList() {
    userMail.setTo(Collections.emptyList());

    assertNotNull(userMail.getTo());
    assertEquals(0, userMail.getTo().size());
  }

  @Test
  void testMultipleRecipients() {
    List<String> recipients =
        Arrays.asList("recipient1@test.com", "recipient2@test.com", "recipient3@test.com");
    userMail.setTo(recipients);

    assertEquals(3, userMail.getTo().size());
    assertTrue(userMail.getTo().contains("recipient2@test.com"));
  }
}
