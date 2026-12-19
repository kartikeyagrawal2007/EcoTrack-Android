// Credit rule, agreed with the college. Change these two numbers when the rule is final.
const POINTS_PER_CREDIT = 100;
const MAX_CREDITS_PER_SEMESTER = 4;

/** Whole credits earned from approved points, capped per semester. */
function creditsFor(approvedPoints) {
  const pts = Math.max(0, Math.floor(approvedPoints || 0));
  return Math.min(Math.floor(pts / POINTS_PER_CREDIT), MAX_CREDITS_PER_SEMESTER);
}

/** Quotes a value for CSV so commas, quotes and newlines cannot break a row. */
function csvCell(v) {
  const s = String(v ?? "");
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}

module.exports = { POINTS_PER_CREDIT, MAX_CREDITS_PER_SEMESTER, creditsFor, csvCell };
