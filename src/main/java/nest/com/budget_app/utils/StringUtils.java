package nest.com.budget_app.utils;

import lombok.experimental.UtilityClass;

@UtilityClass
public class StringUtils {

  public static String toSnakeCase(String s) {
    return s.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
  }
}
