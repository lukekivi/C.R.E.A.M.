/**
 * Key-path flattening for contract checks.
 *
 * Two JSON values satisfy the same contract when they have the same key
 * paths: an object contributes `parent.key` for each of its keys, an
 * array contributes the union of its elements' paths under `parent[]`,
 * and primitives and `null` contribute nothing. Values and types are
 * deliberately ignored.
 */

/**
 * Returns the sorted, de-duplicated key paths of `value`, e.g.
 * `institutions[].accounts[].balance.current`.
 *
 * Throws on an empty array: its element keys would be invisible, so a
 * fixture holding one could hide a nested key from the check.
 */
export function keyPaths(value: unknown): string[] {
  const paths = new Set<string>();
  collect(value, "", paths);
  return [...paths].sort();
}

function collect(value: unknown, path: string, paths: Set<string>): void {
  if (Array.isArray(value)) {
    if (value.length === 0) {
      throw new Error(
        `Empty array at "${path || "<root>"}" hides its element keys.`,
      );
    }
    for (const element of value) {
      collect(element, `${path}[]`, paths);
    }
  } else if (value !== null && typeof value === "object") {
    for (const [key, child] of Object.entries(value)) {
      const childPath = path ? `${path}.${key}` : key;
      paths.add(childPath);
      collect(child, childPath, paths);
    }
  }
}
