# @BitPattern Implementation - Detailed Plan

## Overview
Implement the `@BitPattern` qualifier for the Signedness Checker to prevent misuse of bit pattern values (raw bit representations) in arithmetic operations.

---

## Phase 1: Understanding the Problem

### What is a Bit Pattern?
A bit pattern is a raw bit representation that should NOT be interpreted as a signed or unsigned number. Examples:
- Result of `Double.doubleToLongBits(3.14)` - encodes a double as bits
- Result of bitwise operations on other bit patterns
- Values used with `Double.longBitsToDouble()` to reconstruct floating-point numbers

### Why Restrict Operations?
Arithmetic operations on bit patterns are almost always programming errors:
```java
@BitPattern long bits = Double.doubleToLongBits(3.14);
long bad = bits + 1;  // ERROR: This doesn't make mathematical sense!
double worse = Double.longBitsToDouble(bad);  // Results in garbage
```

### Type Hierarchy Position
```
              @UnknownSignedness (top)
                    /    |    \
                   /     |     \
              @Signed  @Unsigned
                   \     |     /
                    \    |    /
                   @BitPattern
                        |
                @SignednessBottom (bottom)
```

**Key insight:** `@BitPattern` is a subtype of both `@Signed` and `@Unsigned` because:
- A bit pattern CAN be passed where signed/unsigned is expected
- But it has ADDITIONAL restrictions (no arithmetic)

---

## Phase 2: Files to Modify

### File 1: BitPattern.java ✅ DONE
**Location:** `checker-qual/src/main/java/org/checkerframework/checker/signedness/qual/BitPattern.java`

**Status:** Already created

**Purpose:** Define the annotation type

---

### File 2: messages.properties
**Location:** `checker/src/main/java/org/checkerframework/checker/signedness/messages.properties`

**Changes needed:** Add 4 new error message keys

**Purpose:** Define user-facing error messages

---

### File 3: SignednessVisitor.java
**Location:** `checker/src/main/java/org/checkerframework/checker/signedness/SignednessVisitor.java`

**Changes needed:**
1. Import BitPattern class
2. Add helper method to detect @BitPattern
3. Add checks in visitBinary() for arithmetic operations
4. Add checks in visitBinary() for string concatenation
5. Override visitCompoundAssignment() for +=, -=, etc.
6. Override visitUnary() for ++, --

**Purpose:** Implement the checking logic

---

### File 4: BitPatternOperations.java ✅ ENABLED
**Location:** `checker/tests/signedness/BitPatternOperations.java`

**Status:** Test enabled, `// @skip-test` removed

**Purpose:** Verify the implementation works correctly

---

## Phase 3: Implementation Steps

### Step 3.1: Add Error Messages
**Estimated time:** 2 minutes

**File:** `messages.properties`

**What to add:**
```properties
# Add at the end of file, after line 18
operation.bitpattern=arithmetic operation on a bit pattern value; only bitwise operations are allowed%nlhs: %s%nrhs: %s
compound.assignment.bitpattern=compound assignment operation on a bit pattern value%nlhs: %s%nrhs: %s
unary.bitpattern=unary increment/decrement operation on a bit pattern value
bitpattern.concat=string concatenation on a bit pattern value
```

**Testing:** Compile with `./gradlew :checker:compileJava`

**Success criteria:** No compilation errors

---

### Step 3.2: Add Import and Helper Method
**Estimated time:** 3 minutes

**File:** `SignednessVisitor.java`

**Change 1 - Add import (around line 14):**
```java
import org.checkerframework.checker.signedness.qual.BitPattern;
```

**Change 2 - Add helper method (around line 54, after hasSignedAnnotation()):**
```java
/**
 * Returns true if an annotated type is annotated as {@link BitPattern}
 *
 * @param type the annotated type to be checked
 * @return true if the annotated type is annotated as {@link BitPattern}
 */
private boolean hasBitPatternAnnotation(AnnotatedTypeMirror type) {
    return type.hasPrimaryAnnotation(BitPattern.class);
}
```

**Testing:** Compile with `./gradlew :checker:compileJava`

**Success criteria:** No compilation errors

---

### Step 3.3: Add Arithmetic Operation Checks in visitBinary()
**Estimated time:** 10 minutes

**File:** `SignednessVisitor.java`

**Location:** Inside `visitBinary()` method, BEFORE the existing switch statement (around line 80)

**What to add:**
```java
// Check for forbidden arithmetic operations on bit patterns
// Bitwise operations (&, |, ^, ~, <<, >>, >>>) are allowed
// Arithmetic operations (+, -, *, /, %) are NOT allowed
switch (kind) {
    case PLUS:
        // PLUS can be arithmetic or string concatenation
        // String concatenation is checked separately below
        // For now, check if both operands are numeric (not String)
        if (!TypesUtils.isString(leftOpType) && !TypesUtils.isString(rightOpType)) {
            if (hasBitPatternAnnotation(leftOpType)) {
                checker.reportError(leftOp, "operation.bitpattern", kind, leftOpType, rightOpType);
            } else if (hasBitPatternAnnotation(rightOpType)) {
                checker.reportError(rightOp, "operation.bitpattern", kind, leftOpType, rightOpType);
            }
        }
        break;
    case MINUS:
    case MULTIPLY:
    case DIVIDE:
    case REMAINDER:
        // Arithmetic operations are forbidden on bit patterns
        if (hasBitPatternAnnotation(leftOpType)) {
            checker.reportError(leftOp, "operation.bitpattern", kind, leftOpType, rightOpType);
        } else if (hasBitPatternAnnotation(rightOpType)) {
            checker.reportError(rightOp, "operation.bitpattern", kind, leftOpType, rightOpType);
        }
        break;
    default:
        // Other operations (bitwise, comparisons) are checked separately or allowed
        break;
}
```

**Why this approach:**
- We check for arithmetic operations FIRST
- PLUS is special because it can be string concatenation
- We forbid +, -, *, /, % on bit patterns
- Bitwise operations (&, |, ^, <<, >>, >>>) fall through to default and are allowed

**Testing:**
1. Compile with `./gradlew :checker:compileJava`
2. Run test: `./gradlew :checker:SignednessTest --tests "*.BitPatternOperations"`

**Expected at this point:**
- Lines 25, 27, 29 should report errors (arithmetic operations)
- Lines 31, 33, 35, 37, 39 will NOT report errors yet (not implemented)

---

### Step 3.4: Add String Concatenation Check in visitBinary()
**Estimated time:** 5 minutes

**File:** `SignednessVisitor.java`

**Location:** Inside `visitBinary()` method, find where string concatenation is checked

**Context:** Look for code that checks for unsigned values in string concatenation (search for "unsigned.concat")

**What to add (after the unsigned concat check):**
```java
// Check for bit pattern in string concatenation
if (kind == Tree.Kind.PLUS) {
    if (TypesUtils.isString(leftOpType) || TypesUtils.isString(rightOpType)) {
        // This is string concatenation
        AnnotatedTypeMirror nonStringType = TypesUtils.isString(leftOpType) ? rightOpType : leftOpType;
        if (hasBitPatternAnnotation(nonStringType)) {
            checker.reportError(tree, "bitpattern.concat");
        }
    }
}
```

**Alternative simpler approach (if the above doesn't work):**
```java
// After the unsigned.concat check, add:
if (kind == Tree.Kind.PLUS) {
    if ((TypesUtils.isString(leftOpType) && hasBitPatternAnnotation(rightOpType)) ||
        (TypesUtils.isString(rightOpType) && hasBitPatternAnnotation(leftOpType))) {
        checker.reportError(tree, "bitpattern.concat");
    }
}
```

**Testing:**
1. Compile with `./gradlew :checker:compileJava`
2. Run test: `./gradlew :checker:SignednessTest --tests "*.BitPatternOperations"`

**Expected at this point:**
- Lines 25, 27, 29, 39 should report errors
- Lines 31, 33, 35, 37 will NOT report errors yet

---

### Step 3.5: Add visitCompoundAssignment() Method
**Estimated time:** 8 minutes

**File:** `SignednessVisitor.java`

**Location:** Add as a new method, after `visitBinary()` method (around line 180)

**What to add:**
```java
/**
 * Checks compound assignment operations for bit pattern violations.
 *
 * <p>Arithmetic compound assignments (+=, -=, *=, /=, %=) are forbidden on bit patterns.
 * Bitwise compound assignments (&=, |=, ^=, <<=, >>=, >>>=) are allowed.
 */
@Override
public Void visitCompoundAssignment(CompoundAssignmentTree tree, Void p) {
    ExpressionTree var = tree.getVariable();
    ExpressionTree expr = tree.getExpression();

    AnnotatedTypeMirror varType = atypeFactory.getAnnotatedType(var);
    AnnotatedTypeMirror exprType = atypeFactory.getAnnotatedType(expr);

    Tree.Kind kind = tree.getKind();

    // Check for forbidden compound assignments on bit patterns
    switch (kind) {
        case PLUS_ASSIGNMENT:
        case MINUS_ASSIGNMENT:
        case MULTIPLY_ASSIGNMENT:
        case DIVIDE_ASSIGNMENT:
        case REMAINDER_ASSIGNMENT:
            // Arithmetic compound assignments are forbidden
            if (hasBitPatternAnnotation(varType)) {
                checker.reportError(var, "compound.assignment.bitpattern", kind, varType, exprType);
            }
            break;
        case AND_ASSIGNMENT:
        case OR_ASSIGNMENT:
        case XOR_ASSIGNMENT:
        case LEFT_SHIFT_ASSIGNMENT:
        case RIGHT_SHIFT_ASSIGNMENT:
        case UNSIGNED_RIGHT_SHIFT_ASSIGNMENT:
            // Bitwise compound assignments are allowed - no error
            break;
        default:
            // Should not happen
            break;
    }

    return super.visitCompoundAssignment(tree, p);
}
```

**Why this approach:**
- We ONLY check the left-hand side (the variable being assigned to)
- If the variable is a bit pattern, arithmetic compound assignments are forbidden
- Bitwise compound assignments (&=, |=, ^=, <<=, >>=, >>>=) are explicitly allowed

**Testing:**
1. Compile with `./gradlew :checker:compileJava`
2. Run test: `./gradlew :checker:SignednessTest --tests "*.BitPatternOperations"`

**Expected at this point:**
- Lines 25, 27, 29, 31, 33, 39 should report errors
- Lines 35, 37 will NOT report errors yet

---

### Step 3.6: Add visitUnary() Method
**Estimated time:** 6 minutes

**File:** `SignednessVisitor.java`

**Location:** Add as a new method, after `visitCompoundAssignment()`

**What to add:**
```java
/**
 * Checks unary operations for bit pattern violations.
 *
 * <p>Increment and decrement operations (++, --) are forbidden on bit patterns.
 * Bitwise NOT (~) is allowed.
 */
@Override
public Void visitUnary(UnaryTree tree, Void p) {
    ExpressionTree arg = tree.getExpression();
    AnnotatedTypeMirror argType = atypeFactory.getAnnotatedType(arg);

    Tree.Kind kind = tree.getKind();

    // Check for forbidden unary operations on bit patterns
    switch (kind) {
        case PREFIX_INCREMENT:
        case PREFIX_DECREMENT:
        case POSTFIX_INCREMENT:
        case POSTFIX_DECREMENT:
            // Increment/decrement are forbidden on bit patterns
            if (hasBitPatternAnnotation(argType)) {
                checker.reportError(arg, "unary.bitpattern");
            }
            break;
        case UNARY_PLUS:
        case UNARY_MINUS:
            // These are technically arithmetic, but let's be lenient
            // Could argue either way
            if (hasBitPatternAnnotation(argType)) {
                checker.reportError(arg, "unary.bitpattern");
            }
            break;
        case BITWISE_COMPLEMENT:
            // Bitwise NOT (~) is allowed - no error
            break;
        case LOGICAL_COMPLEMENT:
            // Logical NOT (!) doesn't apply to bit patterns (they're not boolean)
            break;
        default:
            // Other unary operations
            break;
    }

    return super.visitUnary(tree, p);
}
```

**Testing:**
1. Compile with `./gradlew :checker:compileJava`
2. Run test: `./gradlew :checker:SignednessTest --tests "*.BitPatternOperations"`

**Expected result:**
- ALL error lines should now be detected: 25, 27, 29, 31, 33, 35, 37, 39
- Test should PASS ✅

---

## Phase 4: Testing Strategy

### 4.1 Unit Testing Approach
Test each operation category separately:
1. ✅ Arithmetic operations (+, -, *, /, %)
2. ✅ Compound assignments (+=, -=, *=, /=, %=)
3. ✅ Unary operations (++, --)
4. ✅ String concatenation
5. ✅ Allowed operations (bitwise &, |, ^, ~, <<, >>, >>>)

### 4.2 Test Execution Commands
```bash
# Compile everything
./gradlew :checker-qual:compileJava
./gradlew :checker:compileJava

# Run just the BitPatternOperations test
./gradlew :checker:SignednessTest --tests "*BitPatternOperations*"

# Run all signedness tests (to ensure we didn't break anything)
./gradlew :checker:SignednessTest

# If test fails, add debug flag
./gradlew :checker:SignednessTest --tests "*BitPatternOperations*" -Pemit.test.debug
```

### 4.3 Expected Test Output
```
BitPatternOperations.java:25: error: (operation.bitpattern)
    long sum = bits + 1L;
               ^
BitPatternOperations.java:27: error: (operation.bitpattern)
    long difference = 2L - bits;
                         ^
BitPatternOperations.java:29: error: (operation.bitpattern)
    int product = pattern * 3;
                          ^
BitPatternOperations.java:31: error: (compound.assignment.bitpattern)
    bits += 4L;
    ^
BitPatternOperations.java:33: error: (compound.assignment.bitpattern)
    pattern -= 1;
    ^
BitPatternOperations.java:35: error: (unary.bitpattern)
    bits++;
    ^
BitPatternOperations.java:37: error: (unary.bitpattern)
    --pattern;
    ^
BitPatternOperations.java:39: error: (bitpattern.concat)
    String s = bits + "";
               ^
```

---

## Phase 5: Potential Issues and Debugging

### Issue 1: "cannot find symbol: TypesUtils"
**Solution:** Add import at top of SignednessVisitor.java:
```java
import org.checkerframework.javacutil.TypesUtils;
```

### Issue 2: "cannot find symbol: UnaryTree"
**Solution:** Add import at top of SignednessVisitor.java:
```java
import com.sun.source.tree.UnaryTree;
```

### Issue 3: String concatenation not detected
**Problem:** The PLUS operation might not be correctly identified as string concatenation

**Debug:** Check if `TypesUtils.isString()` works correctly

**Alternative:** Use a different approach to detect string concatenation:
```java
// Check if result type is String
AnnotatedTypeMirror resultType = atypeFactory.getAnnotatedType(tree);
if (TypesUtils.isString(resultType.getUnderlyingType())) {
    // This is string concatenation
    ...
}
```

### Issue 4: Test fails with wrong line numbers
**Problem:** The test expects errors on specific lines

**Solution:**
1. Check that `// @skip-test` is removed
2. Verify line numbers match the expected errors
3. Ensure no extra blank lines were added/removed

### Issue 5: Too many errors reported
**Problem:** Errors on allowed operations (bitwise operations)

**Solution:** Make sure the switch statements have proper `break` statements and don't fall through to error cases

---

## Phase 6: Verification Checklist

### Code Quality Checks
- [ ] All imports added correctly
- [ ] No unused imports
- [ ] Proper Javadoc comments on new methods
- [ ] Consistent code style with existing code
- [ ] No compiler warnings

### Functionality Checks
- [ ] All 8 test case errors detected
- [ ] No false positives (errors on allowed operations)
- [ ] Error messages are clear and helpful
- [ ] Line numbers in errors are correct

### Integration Checks
- [ ] Full SignednessTest suite still passes
- [ ] No regressions in existing signedness checks
- [ ] Compilation of checker-qual module succeeds
- [ ] Compilation of checker module succeeds

---

## Phase 7: Documentation

### Update Manual (Optional/Future)
If this becomes a permanent feature, document in:
- `docs/manual/signedness-checker.tex`

Add section explaining:
- What `@BitPattern` means
- When to use it
- What operations are allowed/forbidden
- Examples of correct usage

---

## Summary Timeline

| Phase | Task | Time | Status |
|-------|------|------|--------|
| 1 | Understanding | 10 min | ✅ Done |
| 2 | Plan creation | 15 min | ✅ Done |
| 3.1 | Error messages | 2 min | ⬜ TODO |
| 3.2 | Helper method | 3 min | ⬜ TODO |
| 3.3 | Arithmetic checks | 10 min | ⬜ TODO |
| 3.4 | String concat check | 5 min | ⬜ TODO |
| 3.5 | Compound assignment | 8 min | ⬜ TODO |
| 3.6 | Unary operations | 6 min | ⬜ TODO |
| 4 | Testing | 10 min | ⬜ TODO |
| 5 | Debug if needed | 10 min | ⬜ TODO |
| 6 | Final verification | 5 min | ⬜ TODO |
| **Total** | | **~84 min** | |

---

## Next Step

Start with **Step 3.1**: Add error messages to `messages.properties`

This is the safest first step - just adding text, no logic changes.
