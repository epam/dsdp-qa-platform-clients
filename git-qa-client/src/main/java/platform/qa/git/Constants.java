package platform.qa.git;

public final class Constants {

  public static final String BRANCH = "branch";
  public static final String REFS_HEADS = "refs/heads/";
  public static final String CHANGE_ID = "Change-Id";
  public static final String LABELS = "labels";
  public static final String PROJECT_NAME = "projectName";
  public static final String MESSAGE = "message";
  public static final String VERIFIED = "Verified";
  public static final String REVIEWERS = "reviewers";
  public static final String REVISION = "revision";
  public static final String TARGET = "target";
  public static final String COMMIT_MSG = "commit-msg";
  public static final String GROOVY = ".groovy";
  public static final String THEME = "theme";
  public static final String PACKAGE = "package";
  public static final String FIVE_DIEZ = "#####";
  public static final int SUBJECT_LENGTH = 7;
  public static final int CONNECTION_TIMEOUT_MILLIS = 10000;
  public static final int READ_TIMEOUT_MILLIS = 5000;

  private Constants() {
    throw new IllegalStateException("This is utility class!");
  }
}
