package nest.com.budget_app.constants;

import lombok.experimental.UtilityClass;
import nest.com.budget_app.utils.PasswordUtil;

@UtilityClass
public class TestConstants {

  public static final String BEARER_PREFIX = "Bearer ";
  public static final String DUMMY_EMAIL = "test-user@example.com";
  public static final String DUMMY_FIRST_NAME = "first-name";
  public static final String DUMMY_LAST_NAME = "last-name";
  public static final String DUMMY_USERNAME = "user";
  public static final String DUMMY_PASSWORD = "abc";
  public static final String DUMMY_HASH_PASSWORD = PasswordUtil.hashPassword(DUMMY_PASSWORD);
}
