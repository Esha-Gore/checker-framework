package org.checkerframework.checker.signedness.qual;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.checkerframework.framework.qual.SubtypeOf;

/**
 * The value represents a bit pattern (a raw bit representation) rather than a signed or unsigned
 * integer. Bit patterns should not be used in arithmetic operations such as addition, subtraction,
 * multiplication, or comparison. They are commonly used for:
 *
 * <ul>
 *   <li>Bitwise operations: {@code &}, {@code |}, {@code ^}, {@code ~}, {@code <<}, {@code >>},
 *       {@code >>>}
 *   <li>Conversions between floating-point and integer representations: {@code
 *       Double.doubleToLongBits}, {@code Float.floatToIntBits}, etc.
 * </ul>
 *
 * <p>Examples of valid uses:
 *
 * <pre>{@code
 * @BitPattern long bits = Double.doubleToLongBits(3.14);
 * @BitPattern long masked = bits & 0xFFFF;
 * }</pre>
 *
 * <p>Examples of invalid uses (will cause type-checker errors):
 *
 * <pre>{@code
 * @BitPattern long bits = ...;
 * long sum = bits + 1;  // Error: arithmetic on bit patterns
 * bits++;               // Error: increment on bit patterns
 * }</pre>
 *
 * @checker_framework.manual #signedness-checker Signedness Checker
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE_USE, ElementType.TYPE_PARAMETER})
@SubtypeOf({SignednessGlb.class})
public @interface BitPattern {}
