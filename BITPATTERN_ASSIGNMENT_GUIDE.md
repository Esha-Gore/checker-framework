# @BitPattern Annotation - Assignment Guide

## What You Need to Implement

Your assignment is to add support for the `@BitPattern` qualifier to the Signedness Checker. This involves:

1. ✅ **Create the annotation** (DONE - BitPattern.java)
2. ⬜ **Add error messages**
3. ⬜ **Add checker logic**
4. ⬜ **Enable and pass the test**

---

## Step 1: Create the Annotation ✅ COMPLETE

**File:** `checker-qual/src/main/java/org/checkerframework/checker/signedness/qual/BitPattern.java`

This is already created for you. The annotation marks values that represent raw bit patterns (not signed or unsigned integers).

---

## Step 2: Add Error Messages ⬜ TODO

**File:** `checker/src/main/java/org/checkerframework/checker/signedness/messages.properties`

**Action:** Add these lines at the end of the file:

```properties
# BitPattern error messages
operation.bitpattern=arithmetic operation on a bit pattern value; only bitwise operations are allowed%nlhs: %s%nrhs: %s
compound.assignment.bitpattern=compound assignment operation on a bit pattern value%nlhs: %s%nrhs: %s
unary.bitpattern=unary increment/decrement operation on a bit pattern value
bitpattern.concat=string concatenation on a bit pattern value
```

**Why these messages?**
- `operation.bitpattern` - for +, -, *, /, % on bit patterns
- `compound.assignment.bitpattern` - for +=, -=, etc. on bit patterns
- `unary.bitpattern` - for ++, -- on bit patterns
- `bitpattern.concat` - for + with String on bit patterns

---

## Step 3: Add Checker Logic ⬜ TODO

**File:** `checker/src/main/java/org/checkerframework/checker/signedness/SignednessVisitor.java`

### 3a. Add import for BitPattern

At the top of the file (around line 12-14), add:

```java
import org.checkerframework.checker.signedness.qual.BitPattern;
```

### 3b. Add helper method

Add this method after `hasSignedAnnotation()` (around line 54):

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

### 3c. Add bit pattern checks to visitBinary()

In the `visitBinary()` method, add checks BEFORE the existing switch statement (around line 80):

```java
// Check for arithmetic operations on bit patterns
switch (kind) {
    case PLUS:  // Can be arithmetic or string concat - handle concat separately below
    case MINUS:
    case MULTIPLY:
    case DIVIDE:
    case REMAINDER:
        if (kind != Tree.Kind.PLUS) {  // PLUS might be string concat, checked later
            if (hasBitPatternAnnotation(leftOpType)) {
                checker.reportError(leftOp, "operation.bitpattern", kind, leftOpType, rightOpType);
            } else if (hasBitPatternAnnotation(rightOpType)) {
                checker.reportError(rightOp, "operation.bitpattern", kind, leftOpType, rightOpType);
            }
        }
        break;
    default:
        // Other operations might be OK
        break;
}
```

### 3d. Add bit pattern check for string concatenation

Find the part that handles string concatenation (look for "unsigned.concat" around line 120-130). Add a similar check for bit patterns:

```java
// After the unsigned concat check, add:
if (hasBitPatternAnnotation(leftOpType) || hasBitPatternAnnotation(rightOpType)) {
    checker.reportError(tree, "bitpattern.concat");
}
```

### 3e. Override visitCompoundAssignment()

Add a new method to handle +=, -=, etc. (find where other visit methods are defined):

```java
@Override
public Void visitCompoundAssignment(CompoundAssignmentTree tree, Void p) {
    ExpressionTree var = tree.getVariable();
    ExpressionTree expr = tree.getExpression();

    AnnotatedTypeMirror varType = atypeFactory.getAnnotatedType(var);
    AnnotatedTypeMirror exprType = atypeFactory.getAnnotatedType(expr);

    Tree.Kind kind = tree.getKind();

    // Check for compound assignment on bit patterns (only allow bitwise operations)
    switch (kind) {
        case PLUS_ASSIGNMENT:
        case MINUS_ASSIGNMENT:
        case MULTIPLY_ASSIGNMENT:
        case DIVIDE_ASSIGNMENT:
        case REMAINDER_ASSIGNMENT:
            if (hasBitPatternAnnotation(varType)) {
                checker.reportError(var, "compound.assignment.bitpattern", kind, varType, exprType);
            }
            break;
        default:
            // Bitwise compound assignments (&=, |=, ^=, <<=, >>=, >>>=) are OK
            break;
    }

    return super.visitCompoundAssignment(tree, p);
}
```

### 3f. Override visitUnary()

Add a new method to handle ++, -- operations:

```java
@Override
public Void visitUnary(UnaryTree tree, Void p) {
    ExpressionTree arg = tree.getExpression();
    AnnotatedTypeMirror argType = atypeFactory.getAnnotatedType(arg);

    Tree.Kind kind = tree.getKind();

    // Check for increment/decrement on bit patterns
    switch (kind) {
        case PREFIX_INCREMENT:
        case PREFIX_DECREMENT:
        case POSTFIX_INCREMENT:
        case POSTFIX_DECREMENT:
            if (hasBitPatternAnnotation(argType)) {
                checker.reportError(arg, "unary.bitpattern");
            }
            break;
        default:
            // Other unary operations (like bitwise NOT ~) are OK
            break;
    }

    return super.visitUnary(tree, p);
}
```

---

## Step 4: Enable and Test ⬜ TODO

### 4a. The test is already enabled

The file `checker/tests/signedness/BitPatternOperations.java` has `// @skip-test` removed.

### 4b. Compile everything

```bash
./gradlew :checker-qual:compileJava
./gradlew :checker:compileJava
```

### 4c. Run the test

```bash
./gradlew :checker:SignednessTest
```

### 4d. Expected result

The test should PASS with the expected errors:
- Line 25: `(operation.bitpattern)` - bits + 1L
- Line 27: `(operation.bitpattern)` - 2L - bits
- Line 29: `(operation.bitpattern)` - pattern * 3
- Line 31: `(compound.assignment.bitpattern)` - bits += 4L
- Line 33: `(compound.assignment.bitpattern)` - pattern -= 1
- Line 35: `(unary.bitpattern)` - bits++
- Line 37: `(unary.bitpattern)` - --pattern
- Line 39: `(bitpattern.concat)` - bits + ""

---

## Understanding BitPattern

### What is it?
`@BitPattern` marks values that represent raw bit patterns, typically from:
- `Double.doubleToLongBits()` / `Float.floatToIntBits()`
- Bitwise operations on other bit patterns

### What's allowed?
- ✅ Bitwise operations: `&`, `|`, `^`, `~`, `<<`, `>>`, `>>>`
- ✅ Conversions: `Double.longBitsToDouble()`, etc.
- ✅ Bitwise compound assignments: `&=`, `|=`, `^=`, `<<=`, `>>=`, `>>>=`

### What's forbidden?
- ❌ Arithmetic operations: `+`, `-`, `*`, `/`, `%`
- ❌ Comparisons: `<`, `>`, `<=`, `>=` (== and != are OK)
- ❌ Increment/Decrement: `++`, `--`
- ❌ String concatenation: `bits + ""`
- ❌ Arithmetic compound assignments: `+=`, `-=`, `*=`, `/=`, `%=`

---

## Type Hierarchy

```
@UnknownSignedness (top)
       ├── @Signed
       ├── @Unsigned
       └── @BitPattern (subtype of both Signed and Unsigned)

@SignednessBottom (bottom)
```

`@BitPattern` is a subtype of both `@Signed` and `@Unsigned` because bit patterns can be interpreted either way, but they shouldn't be used in arithmetic.

---

## Testing Tips

1. **Incremental testing:** Add one piece at a time and test
2. **Check compilation:** Make sure SignednessVisitor.java compiles after each change
3. **Run the test:** Use `./gradlew :checker:SignednessTest`
4. **Debug:** Add `-Pemit.test.debug` flag to see full javac output

---

## Summary

You need to:
1. ✅ BitPattern.java annotation (DONE)
2. ⬜ Add 4 error messages to messages.properties
3. ⬜ Add 3 methods/checks to SignednessVisitor.java:
   - Helper method: `hasBitPatternAnnotation()`
   - Check in `visitBinary()` for arithmetic and concat
   - Override `visitCompoundAssignment()`
   - Override `visitUnary()`
4. ⬜ Compile and run the test

This is a complete checker feature implementation - good luck!
