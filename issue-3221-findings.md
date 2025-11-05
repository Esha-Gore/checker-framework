# Issue #3221 - Investigation Findings Report

## Executive Summary

**Issue Status:** Partially fixed in 2020, but **incomplete implementation remains**

**Impact:** On Java 9+, the `AnnotationClassLoader` loses the ability to discover classpaths from the system classloader, potentially causing annotation loading failures in certain deployment scenarios.

**Recommended Fix:** Use the `ClassGraph` library (already in use elsewhere in the codebase) to replace URLClassLoader-based classpath discovery.

---

## Detailed Findings

### 1. Original PR #3221 (2020)

**What was fixed:**
- File: `framework/src/main/java/org/checkerframework/framework/source/SourceChecker.java`
- Added `instanceof URLClassLoader` check before casting
- Prevented `ClassCastException` on Java 9+
- **However:** Only fixed error reporting code, not the actual classpath discovery logic

**Git commit:** `747a84af6e301451f5965d581cc5b27d3b582cf3`

**Code changed:**
```java
// OLD (crashes on Java 9+):
ClassLoader cl = ClassLoader.getSystemClassLoader();
URL[] urls = ((URLClassLoader) cl).getURLs();  // ClassCastException!

// NEW (safe but prints warning):
if (cl instanceof URLClassLoader) {
    URL[] urls = ((URLClassLoader) cl).getURLs();
    // ... print classpath
} else {
    msg.add("Cannot print classpath on Java 9+. To see the classpath, use Java 8.");
}
```

---

### 2. Current Issue in AnnotationClassLoader.java

**Location:** `framework/src/main/java/org/checkerframework/framework/type/AnnotationClassLoader.java`

#### Problem Area 1: getClassLoader() method (lines 460-468)

```java
private @Nullable URLClassLoader getClassLoader() {
    ClassLoader result = InternalUtils.getClassLoaderForClass(checker.getClass());
    if (result instanceof URLClassLoader) {
        return (@Nullable URLClassLoader) result;
    } else {
        // Java 9+ use an internal classloader that doesn't support getting URLs. Ignore.
        return null;  // ← Returns null on Java 9+!
    }
}
```

**Issue:** On Java 9+, this returns `null`, which cascades to other problems.

---

#### Problem Area 2: getClasspaths() method (lines 433-451)

```java
private Set<String> getClasspaths() {
    Set<String> paths = new LinkedHashSet<>();

    // add all extension paths
    paths.addAll(SystemUtil.getPathsProperty("java.ext.dirs"));  // ← Deprecated in Java 9!

    // add all paths in CLASSPATH, -cp, and -classpath
    paths.addAll(SystemUtil.getPathsProperty("java.class.path"));  // ✓ Works

    // add all paths that are examined by the classloader
    if (classLoader != null) {  // ← This is null on Java 9+!
        URL[] urls = classLoader.getURLs();
        for (int i = 0; i < urls.length; i++) {
            paths.add(urls[i].getFile().toString());
        }
    }
    // On Java 9+, the last block is completely skipped!

    return Collections.unmodifiableSet(paths);
}
```

**Impact on Java 9+:**
1. ✓ `java.ext.dirs` - deprecated but still queried (may be empty)
2. ✓ `java.class.path` - works correctly
3. ✗ **ClassLoader URLs** - completely skipped (lines 443-448)

---

#### Problem Area 3: getURLFromClasspaths() has a TODO (lines 206-208)

```java
private @Nullable URL getURLFromClasspaths() {
    // TODO: This method could probably be replaced with
    // io.github.classgraph.ClassGraph#getClasspathURIs()

    // ... current implementation relies on getClasspaths()
}
```

**This TODO is the key!** The codebase maintainers already identified ClassGraph as the solution.

---

### 3. Evidence of ClassGraph Already in Use

**SourceChecker.java (lines 3192-3197):**
```java
if (printClasspath) {
    msg.add("Classpath:");
    for (URI uri : new ClassGraph().getClasspathURIs()) {  // ← Modern solution!
        msg.add(uri.toString());
    }
}
```

This code was updated **after** PR #3221 to use ClassGraph, which works on all Java versions (8+).

**Files using ClassGraph:**
1. `framework/src/main/java/org/checkerframework/framework/source/SourceChecker.java` ✓
2. `framework/src/main/java/org/checkerframework/framework/stub/AnnotationFileElementTypes.java` ✓
3. `framework/src/main/java/org/checkerframework/framework/type/AnnotationClassLoader.java` ✗ (NOT YET)

---

### 4. Root Cause Analysis

**Why does the current code partially work?**

On Java 9+, when `classLoader.getURLs()` is unavailable, the code falls back to:
- `System.getProperty("java.class.path")` - This works for most cases

**When does it fail?**

The current implementation will fail when annotations are loaded from:
1. Custom classloaders (not on the system classpath)
2. Module path locations (Java 9+ modular applications)
3. Dynamically added classpath entries
4. Classpath entries not visible in `java.class.path` property

**Real-world impact:**
- **Low** for standard Maven/Gradle builds (classpath is usually set correctly)
- **Medium** for complex deployments with custom classloaders
- **High** for modular Java applications (JPMS)

---

### 5. What ClassGraph Provides

**ClassGraph** is a modern classpath scanning library that:
- ✓ Works on Java 8, 9, 11, 17, 21, 24+
- ✓ Handles URLClassLoader, ModuleClassLoader, and custom classloaders
- ✓ Discovers classpath from all sources (system property, classloader, module path)
- ✓ Already used in 2 other files in the same codebase
- ✓ Well-maintained, actively developed library

**API:**
```java
// Get all classpath URIs (works on Java 8+)
List<URI> classpathURIs = new ClassGraph().getClasspathURIs();
```

---

## Proposed Solution

### Option 1: Use ClassGraph for getClasspaths() [RECOMMENDED]

**Change `getClasspaths()` method (lines 433-451):**

```java
private Set<String> getClasspaths() {
    Set<String> paths = new LinkedHashSet<>();

    // Use ClassGraph to get classpath URIs (works on Java 8+)
    for (URI uri : new ClassGraph().getClasspathURIs()) {
        try {
            paths.add(new File(uri).getAbsolutePath());
        } catch (IllegalArgumentException e) {
            // Some URIs might not be file:// URLs (e.g., jrt:// for modules)
            // In that case, just use the URI string
            paths.add(uri.toString());
        }
    }

    return Collections.unmodifiableSet(paths);
}
```

**Pros:**
- ✓ Simple, clean implementation
- ✓ Uses library already in the dependency tree
- ✓ Future-proof for Java 9+
- ✓ Handles all classpath sources (system property, classloader, modules)
- ✓ Removes deprecated `java.ext.dirs` usage
- ✓ Addresses the TODO comment at line 207

**Cons:**
- Slight behavioral change (might discover more paths than before)
- Need to test with existing test suites

---

### Option 2: Keep current code, add ClassGraph fallback [CONSERVATIVE]

**Change `getClassLoader()` to NOT return null, but still use ClassGraph:**

```java
private Set<String> getClasspaths() {
    Set<String> paths = new LinkedHashSet<>();

    // Try the old approach first (for Java 8 compatibility)
    paths.addAll(SystemUtil.getPathsProperty("java.class.path"));

    // If classLoader is available (Java 8), use it
    if (classLoader != null) {
        URL[] urls = classLoader.getURLs();
        for (int i = 0; i < urls.length; i++) {
            paths.add(urls[i].getFile().toString());
        }
    } else {
        // Java 9+: Use ClassGraph as fallback
        for (URI uri : new ClassGraph().getClasspathURIs()) {
            try {
                paths.add(new File(uri).getAbsolutePath());
            } catch (IllegalArgumentException e) {
                paths.add(uri.toString());
            }
        }
    }

    return Collections.unmodifiableSet(paths);
}
```

**Pros:**
- ✓ Minimal change to existing logic
- ✓ Preserves Java 8 behavior exactly
- ✓ Adds Java 9+ support without breaking anything

**Cons:**
- More complex code
- Maintains deprecated code path

---

### Option 3: Simplify by always using ClassGraph [RADICAL]

**Replace entire `getClasspaths()` and potentially `getURLFromClasspaths()`:**

Use ClassGraph's built-in scanning to find resources directly:
```java
ClassGraph classGraph = new ClassGraph().enableClassInfo();
try (ScanResult scanResult = classGraph.scan()) {
    ResourceList resources = scanResult.getResourcesMatchingPattern(".*" + packageNameWithSlashes + ".*");
    // ... process resources
}
```

**Pros:**
- ✓ Most robust solution
- ✓ Handles complex classloader scenarios
- ✓ Simplifies code significantly

**Cons:**
- Major refactoring required
- Higher risk of breaking existing functionality
- Needs extensive testing

---

## Recommendation

**Implement Option 1** - Replace `getClasspaths()` with ClassGraph

**Rationale:**
1. There's already a TODO comment suggesting this exact solution
2. ClassGraph is already used in the codebase
3. Clean, simple implementation
4. Future-proof for Java 9+
5. Low risk (can be tested with existing test suite)

**Testing Strategy:**
1. Run existing `AnnotationClassLoader` tests
2. Test on Java 8, 11, 17, 21
3. Verify annotation loading still works in all scenarios
4. Check that qual directory discovery works from both JAR and directory sources

---

## Files to Modify

1. **AnnotationClassLoader.java** (primary change)
   - Import `io.github.classgraph.ClassGraph`
   - Modify `getClasspaths()` method (lines 433-451)
   - Remove or update TODO comment (line 207-208)

2. **Potential side effects** (verify no issues):
   - Test files that use `AnnotationClassLoader`
   - Any custom checker implementations

---

## Next Steps

1. ✅ Review findings with stakeholders
2. Choose implementation approach (recommend Option 1)
3. Implement the fix
4. Write/update tests
5. Test on multiple Java versions (8, 11, 17, 21)
6. Create pull request
7. Update documentation if needed

---

## Additional Notes

### Why wasn't this fixed in 2020?

The original PR #3221 only fixed the crash in error reporting code (`SourceChecker.java`). The `AnnotationClassLoader.java` file was not updated because:
- It already had defensive `instanceof` check (doesn't crash)
- The functional degradation was subtle (only affects edge cases)
- The TODO was added but never implemented

### Why fix it now?

- Java 8 is EOL (end of life)
- More projects are using Java 11, 17, 21
- Module system (JPMS) usage is increasing
- The TODO has been sitting there for years
- ClassGraph is already in the codebase and proven to work
