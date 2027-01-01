import React, { useState } from 'react';
import { CheckCircle2, XCircle, RotateCcw } from 'lucide-react';
import { apiRequest } from '../../services/api';

export interface QuizQuestion {
  id: string;
  type: 'MCQ' | 'MULTI_SELECT' | 'NUMERICAL' | 'SCENARIO' | string;
  prompt: string;
  options: string[];
  difficulty: string;
}

interface QuizResultItem {
  questionId: string;
  prompt: string;
  type: string;
  userAnswer: unknown;
  correctAnswer: unknown;
  correct: boolean;
  explanation: string;
}

interface QuizSubmitResponse {
  attemptId: string;
  totalQuestions: number;
  correctCount: number;
  scorePct: number;
  passed: boolean;
  passThresholdPct: number;
  results: QuizResultItem[];
}

interface Props {
  questions: QuizQuestion[];
  attemptType: 'LESSON' | 'TRACK_EXAM';
  trackSlug: string;
  lessonSlug?: string;
  title?: string;
  onSubmitted?: (result: QuizSubmitResponse) => void;
  onRetake?: () => void;
}

export const QuizRunner: React.FC<Props> = ({
  questions, attemptType, trackSlug, lessonSlug, title = 'Knowledge Check', onSubmitted, onRetake,
}) => {
  const [answers, setAnswers] = useState<Record<string, string | string[]>>({});
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<QuizSubmitResponse | null>(null);

  const setSingle = (qId: string, val: string) => {
    setAnswers((prev) => ({ ...prev, [qId]: val }));
  };

  const toggleMulti = (qId: string, opt: string) => {
    setAnswers((prev) => {
      const curr = Array.isArray(prev[qId]) ? (prev[qId] as string[]) : [];
      return {
        ...prev,
        [qId]: curr.includes(opt) ? curr.filter((x) => x !== opt) : [...curr, opt],
      };
    });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (Object.keys(answers).length === 0) {
      setError('Please answer at least one question before submitting.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await apiRequest<QuizSubmitResponse>('/learning/quizzes/submit', {
        method: 'POST',
        body: JSON.stringify({
          attemptType,
          trackSlug,
          lessonSlug: lessonSlug || null,
          answers,
        }),
      });
      setResult(res);
      onSubmitted?.(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to grade quiz. Please try again.');
    } finally {
      setSubmitting(false);
    }
  };

  const resetQuiz = () => {
    setAnswers({});
    setResult(null);
    setError(null);
    onRetake?.();
  };

  if (questions.length === 0) return null;

  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-4 sm:p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-slate-100">{title}</h3>
          <p className="text-[11px] text-slate-400">
            {questions.length} question{questions.length > 1 ? 's' : ''} • Pass score: 70% • Answers revealed only after submission
          </p>
        </div>
        {result && (
          <button
            type="button"
            onClick={resetQuiz}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-700 text-xs text-slate-200 hover:bg-slate-800"
          >
            <RotateCcw className="w-3.5 h-3.5" /> Retake
          </button>
        )}
      </div>

      {result ? (
        <div className="space-y-4">
          <div className={`rounded-lg border p-3 flex flex-wrap items-center justify-between gap-2 ${
            result.passed
              ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-300'
              : 'border-amber-500/40 bg-amber-500/10 text-amber-300'
          }`}>
            <div className="font-semibold text-sm">
              {result.passed ? 'Passed!' : 'Keep Practicing'} — {result.correctCount}/{result.totalQuestions} correct ({Number(result.scorePct).toFixed(0)}%)
            </div>
            <div className="text-[11px]">
              {result.passed ? 'Score recorded to your Academy history.' : `Need ${result.passThresholdPct}% to pass. Review explanations below and retry.`}
            </div>
          </div>

          <div className="space-y-3">
            {result.results.map((r, idx) => (
              <div key={r.questionId} className="rounded-lg border border-slate-800 bg-slate-950/60 p-3 space-y-1.5 text-xs">
                <div className="flex items-start gap-2">
                  {r.correct
                    ? <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
                    : <XCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />}
                  <div className="font-medium text-slate-100">Q{idx + 1}. {r.prompt}</div>
                </div>
                <div className="pl-6 space-y-1 text-[11px]">
                  <div className="text-slate-400">
                    Your answer: <span className={r.correct ? 'text-emerald-300' : 'text-rose-300'}>
                      {Array.isArray(r.userAnswer) ? r.userAnswer.join(', ') : String(r.userAnswer ?? '—')}
                    </span>
                  </div>
                  {!r.correct && (
                    <div className="text-slate-400">
                      Correct answer: <span className="text-emerald-300 font-medium">
                        {Array.isArray(r.correctAnswer) ? r.correctAnswer.join(', ') : String(r.correctAnswer)}
                      </span>
                    </div>
                  )}
                  <div className="text-slate-300 pt-0.5">{r.explanation}</div>
                </div>
              </div>
            ))}
          </div>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4">
          {questions.map((q, idx) => {
            const qInputName = `quiz-${q.id}`;
            return (
              <div key={q.id} className="rounded-lg border border-slate-800 bg-slate-950/50 p-3.5 space-y-2.5">
                <div className="flex items-start justify-between gap-2">
                  <div className="text-xs font-medium text-slate-100">Q{idx + 1}. {q.prompt}</div>
                  <span className="text-[10px] px-2 py-0.5 rounded bg-slate-800 text-slate-300 shrink-0">{q.type}</span>
                </div>

                {q.type === 'NUMERICAL' ? (
                  <div>
                    <label htmlFor={qInputName} className="sr-only">Numeric answer for question {idx + 1}</label>
                    <input
                      id={qInputName}
                      name={qInputName}
                      type="text"
                      inputMode="decimal"
                      placeholder="Enter numeric answer (e.g. 25)"
                      value={typeof answers[q.id] === 'string' ? (answers[q.id] as string) : ''}
                      onChange={(e) => setSingle(q.id, e.target.value)}
                      className="w-full sm:w-64 px-3 py-2 rounded-lg bg-slate-900 border border-slate-700 text-xs text-slate-100 focus:outline-none focus:border-emerald-500"
                    />
                  </div>
                ) : q.type === 'MULTI_SELECT' ? (
                  <div className="space-y-1.5">
                    {q.options.map((opt, oi) => {
                      const optId = `${qInputName}-${oi}`;
                      const selected = Array.isArray(answers[q.id]) && (answers[q.id] as string[]).includes(opt);
                      return (
                        <label
                          key={optId}
                          htmlFor={optId}
                          className={`flex items-center gap-2.5 p-2 rounded-lg border text-xs cursor-pointer transition-colors ${
                            selected ? 'border-emerald-500/50 bg-emerald-500/10 text-emerald-200' : 'border-slate-800 hover:bg-slate-900 text-slate-300'
                          }`}
                        >
                          <input
                            id={optId}
                            name={optId}
                            type="checkbox"
                            checked={selected}
                            onChange={() => toggleMulti(q.id, opt)}
                            className="accent-emerald-500"
                          />
                          <span>{opt}</span>
                        </label>
                      );
                    })}
                  </div>
                ) : (
                  <div className="space-y-1.5">
                    {q.options.map((opt, oi) => {
                      const optId = `${qInputName}-${oi}`;
                      const selected = answers[q.id] === opt;
                      return (
                        <label
                          key={optId}
                          htmlFor={optId}
                          className={`flex items-center gap-2.5 p-2 rounded-lg border text-xs cursor-pointer transition-colors ${
                            selected ? 'border-emerald-500/50 bg-emerald-500/10 text-emerald-200' : 'border-slate-800 hover:bg-slate-900 text-slate-300'
                          }`}
                        >
                          <input
                            id={optId}
                            name={qInputName}
                            type="radio"
                            value={opt}
                            checked={selected}
                            onChange={() => setSingle(q.id, opt)}
                            className="accent-emerald-500"
                          />
                          <span>{opt}</span>
                        </label>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}

          {error && <div className="text-xs text-rose-400">{error}</div>}

          <button
            type="submit"
            disabled={submitting}
            className="px-4 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 disabled:opacity-60 text-slate-950 font-semibold text-xs transition-colors"
          >
            {submitting ? 'Grading...' : 'Submit Answers'}
          </button>
        </form>
      )}
    </div>
  );
};
