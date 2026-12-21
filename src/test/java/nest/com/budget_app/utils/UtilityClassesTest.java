package nest.com.budget_app.utils;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UtilityClassesTest {

  @ParameterizedTest
  @ValueSource(
      classes = {
        DateUtil.class,
        JsonUtil.class,
        MoneyUtil.class,
        PasswordUtil.class,
        StringUtils.class,
        UuidUtil.class
      })
  void utilityClasses_ShouldNotBeInstantiable(Class<?> utilityClass) throws NoSuchMethodException {
    Constructor<?> constructor = utilityClass.getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException thrown =
        assertThrows(InvocationTargetException.class, constructor::newInstance);

    assertAll(
        () -> assertTrue(Modifier.isPrivate(constructor.getModifiers())),
        () -> assertTrue(Modifier.isFinal(utilityClass.getModifiers())),
        () -> assertInstanceOf(UnsupportedOperationException.class, thrown.getCause()));
  }
}
