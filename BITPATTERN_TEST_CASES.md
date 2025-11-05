# @BitPattern Test Cases - Comprehensive Documentation

## Test File
`checker/tests/signedness/BitPatternOperations.java`

---

## Test Structure Overview

The test file contains TWO methods:
1. **allowedUses()** - Operations that SHOULD work (no errors expected)
2. **forbiddenUses()** - Operations that SHOULD fail (errors expected)

---

## Test Method 1: allowedUses()

### Purpose
Verify that legitimate uses of bit patterns do NOT produce type-checker errors.

### Test Cases

#### TC1: Double to Bit Pattern Conversion
```java
@BitPattern long fromDouble = Double.doubleToLongBits(d);
```
**What it tests:** Converting a double to its bit representation
**Why it's allowed:** This is the PRIMARY use case for bit patterns
**Expected:** ✅ No error

---

#### TC2: Double to Raw Bit Pattern Conversion
```java
@BitPattern long fromDoubleRaw = Double.doubleToRawLongBits(d);
```
**What it tests:** Converting a double to raw bits (preserves NaN payload)
**Why it's allowed:** Same as TC1, but preserves all bits of NaN values
**Expected:** ✅ No error
**Note:** `doubleToRawLongBits()` differs from `doubleToLongBits()` only for NaN values

---

#### TC3: Float to Bit Pattern Conversion
```java
@BitPattern int fromFloat = Float.floatToIntBits(f);
```
**What it tests:** Converting a float to its bit representation
**Why it's allowed:** PRIMARY use case for 32-bit bit patterns
**Expected:** ✅ No error

---

#### TC4: Float to Raw Bit Pattern Conversion
```java
@BitPattern int fromFloatRaw = Float.floatToRawIntBits(f);
```
**What it tests:** Converting a float to raw bits
**Why it's allowed:** Same as TC3, preserves NaN payload
**Expected:** ✅ No error

---

#### TC5: Bitwise AND on Bit Pattern
```java
@BitPattern long masked = bits & 0xFFFL;
```
**What it tests:** Applying a bitmask using AND operation
**Why it's allowed:** Bitwise operations are the CORRECT way to manipulate bit patterns
**Expected:** ✅ No error
**Real-world use:** Extracting specific bits, e.g., getting the mantissa of a floating-point number

---

#### TC6: Bitwise OR on Bit Patterns
```java
@BitPattern long combined = bits | fromDouble;
```
**What it tests:** Combining two bit patterns with OR
**Why it's allowed:** Bitwise operations preserve the bit pattern nature
**Expected:** ✅ No error
**Real-world use:** Setting specific bits while preserving others

---

#### TC7: Unsigned Right Shift
```java
@BitPattern long shifted = bits >>> 4;
```
**What it tests:** Shifting bits right without sign extension
**Why it's allowed:** Shift operations are valid bitwise operations
**Expected:** ✅ No error
**Real-world use:** Aligning bit fields, extracting high-order bits
**Note:** Uses `>>>` (unsigned) not `>>` (signed) to avoid sign extension

---

#### TC8: Left Shift
```java
@BitPattern int shiftedPattern = pattern << 2;
```
**What it tests:** Shifting bits left
**Why it's allowed:** Shift operations are valid bitwise operations
**Expected:** ✅ No error
**Real-world use:** Aligning bit fields, creating bit masks

---

#### TC9: Bitwise NOT (Complement)
```java
@BitPattern long complemented = ~bits;
```
**What it tests:** Flipping all bits
**Why it's allowed:** Bitwise NOT is a valid operation on bit patterns
**Expected:** ✅ No error
**Real-world use:** Creating inverse masks

---

#### TC10: Bit Pattern to Double Conversion
```java
Double.longBitsToDouble(bits);
```
**What it tests:** Converting bit pattern back to double
**Why it's allowed:** This is the INTENDED use of bit patterns
**Expected:** ✅ No error
**Note:** Result is not stored, just testing the operation is allowed

---

#### TC11: Bit Pattern with Bitwise Operation to Double
```java
Double.longBitsToDouble(masked | 1L);
```
**What it tests:** Combining bitwise operation with conversion in one expression
**Why it's allowed:** Bitwise operations on bit patterns remain bit patterns
**Expected:** ✅ No error
**Real-world use:** Setting/clearing specific bits before converting to double

---

#### TC12: Bit Pattern to Float Conversion
```java
Float.intBitsToFloat(pattern);
```
**What it tests:** Converting 32-bit pattern back to float
**Why it's allowed:** Intended use of bit patterns
**Expected:** ✅ No error

---

#### TC13: Using Converted Bit Pattern
```java
Float.intBitsToFloat(fromFloat);
```
**What it tests:** Round-trip conversion (float → bits → float)
**Why it's allowed:** Demonstrates the full use case
**Expected:** ✅ No error
**Real-world use:** Serialization, bit manipulation of floating-point values

---

## Test Method 2: forbiddenUses()

### Purpose
Verify that MISUSES of bit patterns ARE caught by the type checker.

### Test Cases

#### TC14: Addition on Bit Pattern (Line 25)
```java
// :: error: (operation.bitpattern)
long sum = bits + 1L;
```
**What it tests:** Arithmetic addition on a bit pattern
**Why it's forbidden:** Adding to a bit pattern doesn't make sense
**Error expected:** `operation.bitpattern`
**Explanation:** If `bits` represents `3.14` in bit form, `bits + 1` doesn't represent `4.14`
**Common mistake:** Trying to "adjust" a bit pattern arithmetically

---

#### TC15: Subtraction from Bit Pattern (Line 27)
```java
// :: error: (operation.bitpattern)
long difference = 2L - bits;
```
**What it tests:** Arithmetic subtraction involving a bit pattern
**Why it's forbidden:** Subtraction from/of bit patterns is meaningless
**Error expected:** `operation.bitpattern`
**Note:** This tests bit pattern on RIGHT side of operator

---

#### TC16: Multiplication on Bit Pattern (Line 29)
```java
// :: error: (operation.bitpattern)
int product = pattern * 3;
```
**What it tests:** Arithmetic multiplication on a bit pattern
**Why it's forbidden:** Multiplying a bit pattern is nonsensical
**Error expected:** `operation.bitpattern`
**Example misuse:** Thinking you can "scale" a floating-point value by multiplying its bits

---

#### TC17: Addition Assignment (Line 31)
```java
// :: error: (compound.assignment.bitpattern)
bits += 4L;
```
**What it tests:** Compound addition assignment on bit pattern
**Why it's forbidden:** Same as TC14, but modifies in place
**Error expected:** `compound.assignment.bitpattern`
**Note:** This is worse than TC14 because it modifies the original variable

---

#### TC18: Subtraction Assignment (Line 33)
```java
// :: error: (compound.assignment.bitpattern)
pattern -= 1;
```
**What it tests:** Compound subtraction assignment
**Why it's forbidden:** Arithmetic compound assignment on bit pattern
**Error expected:** `compound.assignment.bitpattern`
**Common mistake:** Trying to "decrement" a bit pattern

---

#### TC19: Post-increment (Line 35)
```java
// :: error: (unary.bitpattern)
bits++;
```
**What it tests:** Post-increment operator on bit pattern
**Why it's forbidden:** Increment is arithmetic (+1)
**Error expected:** `unary.bitpattern`
**Note:** Post-increment returns old value, then increments
**Why it matters:** Often used in loops - would corrupt bit patterns

---

#### TC20: Pre-decrement (Line 37)
```java
// :: error: (unary.bitpattern)
--pattern;
```
**What it tests:** Pre-decrement operator on bit pattern
**Why it's forbidden:** Decrement is arithmetic (-1)
**Error expected:** `unary.bitpattern`
**Note:** Pre-decrement decrements first, then returns new value

---

#### TC21: String Concatenation (Line 39)
```java
// :: error: (bitpattern.concat)
String s = bits + "";
```
**What it tests:** Converting bit pattern to string via concatenation
**Why it's forbidden:** The string representation of bits is misleading
**Error expected:** `bitpattern.concat`
**Explanation:** If `bits = -4616189618054758400L` (3.14 in bits), the string "-4616..." is confusing
**Correct approach:** Use `Double.longBitsToDouble(bits)` then convert to string

---

## Additional Test Cases (Not in Current File)

### Comparison Operations (Debatable)
These are NOT tested in the current file but could be added:

#### TC22: Less-than Comparison
```java
// Should this be an error?
boolean less = bits < otherBits;
```
**Discussion:** Comparing bit patterns might make sense for equality, but not ordering
**Current behavior:** Probably allowed (not explicitly forbidden)
**Recommendation:** Could argue either way

#### TC23: Equality Comparison
```java
// Should this be allowed?
boolean equal = bits == otherBits;
```
**Discussion:** Checking if two bit patterns are identical makes sense
**Current behavior:** Probably allowed
**Recommendation:** ALLOW - useful for checking if floating-point values are bit-identical

---

### Bitwise Compound Assignments (Should be Allowed)
These should NOT produce errors:

#### TC24: Bitwise AND Assignment
```java
// Should be allowed
bits &= 0xFFFF;
```
**Expected:** ✅ No error
**Why:** Bitwise compound assignments are valid on bit patterns

#### TC25: Bitwise OR Assignment
```java
// Should be allowed
bits |= 0x8000;
```
**Expected:** ✅ No error

#### TC26: Bitwise XOR Assignment
```java
// Should be allowed
bits ^= mask;
```
**Expected:** ✅ No error

---

## Error Message Reference

| Error Key | Message | When to Use |
|-----------|---------|-------------|
| `operation.bitpattern` | arithmetic operation on a bit pattern value | +, -, *, /, % operations |
| `compound.assignment.bitpattern` | compound assignment operation on a bit pattern value | +=, -=, *=, /=, %= |
| `unary.bitpattern` | unary increment/decrement operation on a bit pattern value | ++, -- |
| `bitpattern.concat` | string concatenation on a bit pattern value | + with String |

---

## Test Execution Checklist

### Before Running Tests
- [ ] Error messages added to `messages.properties`
- [ ] `hasBitPatternAnnotation()` helper added
- [ ] Binary operation checks added
- [ ] String concatenation check added
- [ ] `visitCompoundAssignment()` method added
- [ ] `visitUnary()` method added
- [ ] Code compiles without errors

### Running Tests
```bash
# Compile
./gradlew :checker:compileJava

# Run test
./gradlew :checker:SignednessTest --tests "*BitPatternOperations*"

# If test fails, run with debug
./gradlew :checker:SignednessTest --tests "*BitPatternOperations*" -Pemit.test.debug
```

### Expected Results
```
Total test cases: 21 (13 allowed + 8 forbidden)
Expected errors: 8
- Line 25: operation.bitpattern
- Line 27: operation.bitpattern
- Line 29: operation.bitpattern
- Line 31: compound.assignment.bitpattern
- Line 33: compound.assignment.bitpattern
- Line 35: unary.bitpattern
- Line 37: unary.bitpattern
- Line 39: bitpattern.concat
```

### Success Criteria
- [ ] All 8 expected errors detected
- [ ] No false positives on allowed operations (lines 6-20)
- [ ] Error messages are clear and helpful
- [ ] Line numbers match exactly
- [ ] Test passes: `BUILD SUCCESSFUL`

---

## Debugging Guide

### If Fewer Than 8 Errors
**Problem:** Some checks not implemented

**Solutions:**
1. Check arithmetic operations (lines 25, 27, 29)
   - Verify binary operation checks in `visitBinary()`
2. Check compound assignments (lines 31, 33)
   - Verify `visitCompoundAssignment()` exists and is called
3. Check unary operations (lines 35, 37)
   - Verify `visitUnary()` exists and is called
4. Check string concatenation (line 39)
   - Verify string concat check in `visitBinary()`

### If More Than 8 Errors
**Problem:** False positives on allowed operations

**Solutions:**
1. Check that bitwise operations are NOT flagged
   - Verify switch cases have proper `break` statements
   - Ensure `&, |, ^, ~, <<, >>, >>>` fall through to allowed cases
2. Check that conversions are NOT flagged
   - `Double.longBitsToDouble()` should not trigger errors
   - `Float.intBitsToFloat()` should not trigger errors

### If Wrong Line Numbers
**Problem:** Test file modified incorrectly

**Solution:** Verify `// @skip-test` is removed and no other lines added/removed

### If Compilation Fails
**Problem:** Missing imports or syntax errors

**Solution:** Check all required imports are present:
```java
import org.checkerframework.checker.signedness.qual.BitPattern;
import org.checkerframework.javacutil.TypesUtils;
import com.sun.source.tree.UnaryTree;
```

---

## Real-World Scenarios

### Scenario 1: Floating-Point Bit Manipulation
```java
// CORRECT usage
double value = 3.14;
@BitPattern long bits = Double.doubleToLongBits(value);
@BitPattern long withoutSignBit = bits & 0x7FFFFFFFFFFFFFFFL;
double absValue = Double.longBitsToDouble(withoutSignBit);
// absValue == 3.14 (sign bit cleared)
```

### Scenario 2: INCORRECT Attempt to Scale
```java
// WRONG - This would be caught by the checker
double value = 3.14;
@BitPattern long bits = Double.doubleToLongBits(value);
bits *= 2;  // ERROR: operation.bitpattern
double result = Double.longBitsToDouble(bits);
// result is NOT 6.28, it's garbage!
```

### Scenario 3: Fast Inverse Square Root (Quake III)
```java
// Famous algorithm from Quake III
float fastInverseSqrt(float x) {
    @BitPattern int bits = Float.floatToIntBits(x);
    @BitPattern int magic = 0x5f3759df - (bits >>> 1);  // Bitwise operations OK
    float y = Float.intBitsToFloat(magic);
    return y * (1.5f - 0.5f * x * y * y);  // Uses float arithmetic, not bit arithmetic
}
```

---

## Summary

**Total test cases:** 21
**Allowed operations:** 13 (should produce 0 errors)
**Forbidden operations:** 8 (should produce 8 errors)
**Implementation complexity:** Medium
**Estimated time:** 45-60 minutes

The test suite comprehensively validates that:
1. ✅ Bitwise operations on bit patterns work correctly
2. ✅ Conversions to/from floating-point work correctly
3. ❌ Arithmetic operations on bit patterns are forbidden
4. ❌ String concatenation of bit patterns is forbidden
5. ❌ Increment/decrement of bit patterns is forbidden
