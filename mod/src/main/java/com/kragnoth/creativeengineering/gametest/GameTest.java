package com.kragnoth.creativeengineering.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a playtest, as vanilla's annotation of the same name did up to 1.21.4. {@link Playtests} registers the marked methods. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface GameTest {
    /** Structure below data/creativeengineering/structure/. */
    String template();

    int timeoutTicks();
}
