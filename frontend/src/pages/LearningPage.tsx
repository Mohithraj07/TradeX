import React, { useEffect, useState, useCallback } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  Award, Bookmark, BookOpen, CheckCircle2, ChevronLeft, ChevronRight,
  Clock, ExternalLink, Flame, GraduationCap, Search, ShieldAlert,
  Sparkles, Target, AlertTriangle, Calculator,
} from 'lucide-react';
import { apiRequest } from '../services/api';
import { SafeMarkdown } from '../components/learning/SafeMarkdown';
import { QuizRunner, QuizQuestion } from '../components/learning/QuizRunner';

interface TrackSummary {
  id: string;
  slug: string;
  trackNumber: number;
  title: string;
  description: string;
  trackType: 'CORE' | 'SPECIAL';
  difficulty: string;
  estimatedHours: number;
  prerequisites: string;
  lessonCount: number;
  questionCount: number;
  completedCount: number;
  progressPct: number;
  enrolled: boolean;
  examPassed: boolean;
  certificateEligible: boolean;
}

interface TrackLessonItem {
  id: string;
  slug: string;
  moduleGroup: string;
  title: string;
  difficulty: string;
  durationMin: number;
  summary: string;
  relatedFeature: string;
  relatedRoute: string;
  status: string;
  bookmarked: boolean;
  quizCount: number;
  sourceCount: number;
}

interface TrackDetail extends TrackSummary {
  totalDurationMin: number;
  objectives: string[];
  modules: { name: string; lessons: TrackLessonItem[] }[];
  lessons: TrackLessonItem[];
}

interface LessonSource {
  authority: string;
  title: string;
  url: string;
  accessedDate: string;
}

interface LessonDetail {
  id: string;
  slug: string;
  trackSlug: string;
  trackTitle: string;
  trackType: string;
  moduleGroup: string;
  title: string;
  difficulty: string;
  durationMin: number;
  summary: string;
  introduction: string;
  objectives: string[];
  explanationMd: string;
  keyTerms: { term: string; definition: string }[];
  examplesMd: string;
  formulasMd: string;
  commonMistakes: string[];
  riskWarnings: string[];
  exerciseMd: string;
  relatedFeature: string;
  relatedRoute: string;
  effectiveDate?: string | null;
  prerequisites: string;
  contentVersion: number;
  sources: LessonSource[];
  quiz: QuizQuestion[];
  prevLesson: { slug: string; title: string } | null;
  nextLesson: { slug: string; title: string } | null;
  status: string;
  progressPct: number;
  exerciseCompleted: boolean;
  bookmarked: boolean;
  note: string;
}

interface OverviewData {
  totalTracks: number;
  coreTracks: number;
  specialTracks: number;
  totalLessons: number;
  totalQuestions: number;
  totalSources: number;
  completedLessons: number;
  overallProgressPct: number;
  enrolledTracks: number;
  bookmarkedLessons: number;
  passedQuizzes: number;
  totalQuizAttempts: number;
  streakDays: number;
  continueLearning: { slug: string; title: string; difficulty: string; durationMin: number; trackSlug: string; trackTitle: string; status: string }[];
  recentlyCompleted: { slug: string; title: string; trackSlug: string; trackTitle: string; completedAt: string }[];
  recommendedTracks: TrackSummary[];
  achievements: { code: string; title: string; description: string; earnedAt: string }[];
  certificateDisclaimer: string;
}

interface CertificateData {
  certificateId: string;
  learnerName: string;
  trackTitle: string;
  trackSlug: string;
  lessonCount: number;
  issuedDate: string;
  disclaimer: string;
}

const DIFF_STYLE: Record<string, string> = {
  BEGINNER: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  INTERMEDIATE: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  ADVANCED: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
};

const FEATURE_LABELS: Record<string, string> = {
  TRADING: 'Open Trading Terminal',
  MARKETS: 'Explore Markets',
  HOLDINGS: 'Open Holdings',
  ORDERS: 'Inspect Orders',
  WATCHLISTS: 'Open Watchlists',
  HEATMAP: 'View Market Heatmap',
  SIMULATION: 'Launch Historical Simulator',
  RISK_CALCULATOR: 'Open Risk Calculator',
  COACH: 'Open Performance Coach',
  ANALYTICS: 'Open Analytics Dashboard',
  JOURNAL: 'Open Trading Journal',
  NEWS: 'Open Market News',
  CALENDAR: 'Open Economic Calendar',
  SETTINGS: 'Open Settings & Profile',
  DASHBOARD: 'Go to Dashboard',
};

export const LearningPage: React.FC = () => {
  const { trackSlug, lessonSlug } = useParams<{ trackSlug?: string; lessonSlug?: string }>();
  const navigate = useNavigate();

  if (lessonSlug) {
    return <LessonReaderView lessonSlug={lessonSlug} />;
  }
  if (trackSlug) {
    return <TrackDetailView trackSlug={trackSlug} onBack={() => navigate('/learning')} />;
  }
  return <AcademyHomeView />;
};

const AcademyHomeView: React.FC = () => {
  const [tab, setTab] = useState<'CATALOG' | 'DASHBOARD' | 'BOOKMARKS'>('CATALOG');
  const [overview, setOverview] = useState<OverviewData | null>(null);
  const [tracks, setTracks] = useState<TrackSummary[]>([]);
  const [bookmarks, setBookmarks] = useState<TrackLessonItem[]>([]);
  const [quizHistory, setQuizHistory] = useState<{ id: string; trackTitle: string; lessonTitle?: string; attemptType: string; scorePct: number; passed: boolean; submittedAt: string }[]>([]);
  const [typeFilter, setTypeFilter] = useState<string>('ALL');
  const [diffFilter, setDiffFilter] = useState<string>('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, tr] = await Promise.all([
        apiRequest<OverviewData>('/learning/overview'),
        apiRequest<TrackSummary[]>('/learning/tracks'),
      ]);
      setOverview(ov);
      setTracks(tr);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load Learning Academy.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (tab === 'BOOKMARKS') {
      apiRequest<TrackLessonItem[]>('/learning/lessons?bookmarked=true').then(setBookmarks).catch(() => {});
    } else if (tab === 'DASHBOARD') {
      apiRequest<{ id: string; trackTitle: string; lessonTitle?: string; attemptType: string; scorePct: number; passed: boolean; submittedAt: string }[]>('/learning/quizzes/history')
        .then(setQuizHistory)
        .catch(() => {});
    }
  }, [tab]);

  const filteredTracks = tracks.filter((t) => {
    if (typeFilter !== 'ALL' && t.trackType !== typeFilter) return false;
    if (diffFilter !== 'ALL' && t.difficulty !== diffFilter) return false;
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      if (!t.title.toLowerCase().includes(q) && !t.description.toLowerCase().includes(q)) return false;
    }
    return true;
  });

  return (
    <div className="space-y-5">
      {/* Hero Banner */}
      <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-4 sm:p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4 min-w-0">
        <div className="space-y-1.5 min-w-0">
          <div className="inline-flex items-center gap-1.5 text-[11px] font-semibold text-emerald-400">
            <GraduationCap className="w-4 h-4 shrink-0" /> TRADEX FINANCIAL EDUCATION ACADEMY
          </div>
          <h1 className="text-lg sm:text-xl font-bold text-slate-100">From Beginner to Disciplined Market Analyst</h1>
          <p className="text-xs text-slate-400 max-w-2xl">
            15 core tracks + 5 special topic modules authored from authoritative public sources (SEBI, NISM, NSE, RBI, AMFI, Investor.gov, FINRA) — linked directly to TradeX paper-trading simulators. Educational only; zero real-money execution.
          </p>
        </div>
        {overview && (
          <div className="w-full lg:w-56 shrink-0 rounded-lg border border-slate-800 bg-slate-950/60 p-3.5 space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="text-slate-400">Overall Progress</span>
              <span className="font-bold text-emerald-400 tabular-nums">{overview.overallProgressPct}%</span>
            </div>
            <div className="h-2 rounded-full bg-slate-800 overflow-hidden">
              <div className="h-full bg-emerald-500 transition-all" style={{ width: `${overview.overallProgressPct}%` }} />
            </div>
            <div className="text-[11px] text-slate-400 tabular-nums">
              {overview.completedLessons} / {overview.totalLessons} lessons completed
            </div>
          </div>
        )}
      </div>

      {/* Stat Cards */}
      {overview && (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3 min-w-0">
          <StatCard label="Tracks" value={`${overview.totalTracks}`} sub={`${overview.coreTracks} Core • ${overview.specialTracks} Special`} icon={<BookOpen className="w-4 h-4 text-emerald-400" />} />
          <StatCard label="Lessons" value={`${overview.totalLessons}`} sub={`${overview.totalSources} Official Sources`} icon={<Target className="w-4 h-4 text-sky-400" />} />
          <StatCard label="Quiz Bank" value={`${overview.totalQuestions}`} sub={`${overview.passedQuizzes} Passed`} icon={<Sparkles className="w-4 h-4 text-amber-400" />} />
          <StatCard label="Streak" value={`${overview.streakDays}d`} sub={`${overview.enrolledTracks} Enrolled`} icon={<Flame className="w-4 h-4 text-orange-400" />} />
          <StatCard label="Badges" value={`${overview.achievements.length}`} sub={`${overview.bookmarkedLessons} Bookmarks`} icon={<Award className="w-4 h-4 text-purple-400" />} />
        </div>
      )}

      {/* Navigation Tabs */}
      <div className="flex flex-wrap items-center gap-2 border-b border-slate-800 pb-2">
        {[
          { key: 'CATALOG', label: 'All Tracks & Paths' },
          { key: 'DASHBOARD', label: 'Progress & Quiz History' },
          { key: 'BOOKMARKS', label: 'Bookmarks & Saved' },
        ].map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => setTab(item.key as 'CATALOG' | 'DASHBOARD' | 'BOOKMARKS')}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-medium transition-colors ${
              tab === item.key
                ? 'bg-emerald-500 text-slate-950 font-semibold'
                : 'bg-slate-900 border border-slate-800 text-slate-300 hover:bg-slate-800'
            }`}
          >
            {item.label}
          </button>
        ))}
      </div>

      {error && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 p-3 text-xs text-rose-300">{error}</div>
      )}

      {tab === 'CATALOG' && (
        <div className="space-y-5">
          {/* Continue Learning */}
          {overview && overview.continueLearning.length > 0 && (
            <div className="space-y-2">
              <h2 className="text-sm font-semibold text-slate-100">Continue Learning</h2>
              <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {overview.continueLearning.slice(0, 3).map((c) => (
                  <Link
                    key={c.slug}
                    to={`/learning/lesson/${c.slug}`}
                    className="rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-3 hover:bg-emerald-500/10 transition-colors"
                  >
                    <div className="text-[10px] text-emerald-400 font-medium">{c.trackTitle}</div>
                    <div className="text-xs font-semibold text-slate-100 mt-0.5">{c.title}</div>
                    <div className="text-[11px] text-slate-400 mt-1 flex items-center justify-between">
                      <span>{c.status === 'COMPLETED' ? 'Completed ✓' : 'In Progress'}</span>
                      <span>{c.durationMin}m</span>
                    </div>
                  </Link>
                ))}
              </div>
            </div>
          )}

          {/* Filters */}
          <div className="flex flex-col sm:flex-row gap-2.5">
            <div className="relative flex-1">
              <label htmlFor="academy-search" className="sr-only">Search learning tracks</label>
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                id="academy-search"
                name="academySearch"
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search tracks (e.g., Options, Mutual Funds, Risk, Taxes, Crypto)..."
                className="w-full pl-9 pr-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-xs text-slate-100 focus:outline-none focus:border-emerald-500"
              />
            </div>
            <label htmlFor="academy-type-filter" className="sr-only">Filter by track type</label>
            <select
              id="academy-type-filter"
              name="academyTypeFilter"
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value)}
              className="px-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-xs text-slate-200 focus:outline-none focus:border-emerald-500"
            >
              <option value="ALL">All Types (20)</option>
              <option value="CORE">Core Tracks (15)</option>
              <option value="SPECIAL">Special Topics (5)</option>
            </select>
            <label htmlFor="academy-diff-filter" className="sr-only">Filter by difficulty</label>
            <select
              id="academy-diff-filter"
              name="academyDiffFilter"
              value={diffFilter}
              onChange={(e) => setDiffFilter(e.target.value)}
              className="px-3 py-2 rounded-lg bg-slate-900 border border-slate-800 text-xs text-slate-200 focus:outline-none focus:border-emerald-500"
            >
              <option value="ALL">All Levels</option>
              <option value="BEGINNER">Beginner</option>
              <option value="INTERMEDIATE">Intermediate</option>
              <option value="ADVANCED">Advanced</option>
            </select>
          </div>

          {/* Tracks Grid */}
          {loading ? (
            <div className="text-xs text-slate-400 py-8 text-center">Loading academy curriculum...</div>
          ) : filteredTracks.length === 0 ? (
            <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-6 text-center text-xs text-slate-400">
              No tracks match your current filter. Try clearing the search box.
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-2 xl:grid-cols-3 gap-4 min-w-0">
              {filteredTracks.map((t) => (
                <Link
                  key={t.slug}
                  to={`/learning/track/${t.slug}`}
                  className="group rounded-xl border border-slate-800 bg-slate-900/60 hover:border-emerald-500/40 hover:bg-slate-900 p-4 flex flex-col justify-between gap-3 transition-all"
                >
                  <div className="space-y-2">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-[10px] font-semibold text-emerald-400 uppercase tracking-wide">
                        {t.trackType === 'CORE' ? `Track ${t.trackNumber}` : 'Special Topic'}
                      </span>
                      <span className={`text-[10px] px-2 py-0.5 rounded border font-medium ${DIFF_STYLE[t.difficulty] || 'border-slate-700 text-slate-300'}`}>
                        {t.difficulty}
                      </span>
                    </div>
                    <h3 className="text-sm font-bold text-slate-100 group-hover:text-emerald-300 transition-colors">
                      {t.title}
                    </h3>
                    <p className="text-xs text-slate-400 line-clamp-2">{t.description}</p>
                  </div>
                  <div className="space-y-2 pt-1">
                    <div className="flex items-center justify-between text-[11px] text-slate-400 tabular-nums">
                      <span>{t.lessonCount} lessons • {t.questionCount} quiz Qs</span>
                      <span className="inline-flex items-center gap-1"><Clock className="w-3 h-3" /> {t.estimatedHours}h</span>
                    </div>
                    <div className="h-1.5 rounded-full bg-slate-800 overflow-hidden">
                      <div className="h-full bg-emerald-500" style={{ width: `${t.progressPct}%` }} />
                    </div>
                    <div className="flex items-center justify-between text-[11px]">
                      <span className="text-slate-400 tabular-nums">{t.completedCount}/{t.lessonCount} completed ({t.progressPct}%)</span>
                      <span className="text-emerald-400 font-medium">{t.certificateEligible ? 'Certificate Ready' : 'Explore →'}</span>
                    </div>
                  </div>
                </Link>
              ))}
            </div>
          )}

          {/* Achievements Disclaimer Footer */}
          {overview && (
            <div className="rounded-lg border border-slate-800 bg-slate-900/40 p-3 flex items-start gap-2.5 text-[11px] text-slate-400">
              <ShieldAlert className="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
              <span>{overview.certificateDisclaimer}</span>
            </div>
          )}
        </div>
      )}

      {tab === 'DASHBOARD' && (
        <div className="space-y-5">
          {overview && overview.achievements.length > 0 && (
            <div className="space-y-2">
              <h2 className="text-sm font-semibold text-slate-100">Earned Achievements</h2>
              <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3">
                {overview.achievements.map((a) => (
                  <div key={a.code} className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-3">
                    <div className="text-xs font-semibold text-emerald-300 flex items-center gap-1.5">
                      <Award className="w-3.5 h-3.5" /> {a.title}
                    </div>
                    <div className="text-[11px] text-slate-300 mt-1">{a.description}</div>
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="space-y-2">
            <h2 className="text-sm font-semibold text-slate-100">Recent Quiz & Exam Attempts</h2>
            {quizHistory.length === 0 ? (
              <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-5 text-xs text-slate-400 text-center">
                No quiz attempts yet. Open any lesson and complete its Knowledge Check to track your progress.
              </div>
            ) : (
              <div className="overflow-x-auto rounded-lg border border-slate-800">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-900 text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2.5 px-3">Track / Lesson</th>
                      <th className="py-2.5 px-3">Type</th>
                      <th className="py-2.5 px-3">Score</th>
                      <th className="py-2.5 px-3">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {quizHistory.map((h) => (
                      <tr key={h.id} className="bg-slate-950/40">
                        <td className="py-2 px-3 text-slate-100">{h.lessonTitle || h.trackTitle}</td>
                        <td className="py-2 px-3 text-slate-400">{h.attemptType === 'TRACK_EXAM' ? 'Track Exam' : 'Lesson Quiz'}</td>
                        <td className="py-2 px-3 tabular-nums">{Number(h.scorePct).toFixed(0)}%</td>
                        <td className="py-2 px-3">
                          <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${h.passed ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'}`}>
                            {h.passed ? 'PASSED' : 'RETRY'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'BOOKMARKS' && (
        <div className="space-y-3">
          {bookmarks.length === 0 ? (
            <div className="rounded-lg border border-slate-800 bg-slate-900/50 p-6 text-center text-xs text-slate-400">
              No bookmarked lessons yet. Click the bookmark button inside any lesson to save it here.
            </div>
          ) : (
            <div className="grid md:grid-cols-2 gap-3">
              {bookmarks.map((b) => (
                <Link
                  key={b.slug}
                  to={`/learning/lesson/${b.slug}`}
                  className="rounded-lg border border-slate-800 bg-slate-900/60 p-3.5 hover:border-emerald-500/40 transition-colors"
                >
                  <div className="text-[10px] text-emerald-400">{b.moduleGroup} • {b.difficulty}</div>
                  <div className="text-xs font-semibold text-slate-100 mt-0.5">{b.title}</div>
                  <div className="text-[11px] text-slate-400 mt-1 line-clamp-2">{b.summary}</div>
                </Link>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

const TrackDetailView: React.FC<{ trackSlug: string; onBack: () => void }> = ({ trackSlug, onBack }) => {
  const [track, setTrack] = useState<TrackDetail | null>(null);
  const [examQuestions, setExamQuestions] = useState<QuizQuestion[] | null>(null);
  const [cert, setCert] = useState<CertificateData | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadTrack = useCallback(async () => {
    try {
      const data = await apiRequest<TrackDetail>(`/learning/tracks/${trackSlug}`);
      setTrack(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Unable to load track.');
    }
  }, [trackSlug]);

  useEffect(() => {
    loadTrack();
  }, [loadTrack]);

  const startExam = async () => {
    const res = await apiRequest<{ questions: QuizQuestion[] }>(`/learning/tracks/${trackSlug}/exam?limit=8`);
    setExamQuestions(res.questions);
  };

  const viewCertificate = async () => {
    try {
      const c = await apiRequest<CertificateData>(`/learning/certificates/${trackSlug}`);
      setCert(c);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Certificate not unlocked yet.');
    }
  };

  if (error) return <div className="text-xs text-rose-400 p-4">{error}</div>;
  if (!track) return <div className="text-xs text-slate-400 p-4">Loading track...</div>;

  return (
    <div className="space-y-5">
      <button type="button" onClick={onBack} className="inline-flex items-center gap-1 text-xs text-slate-400 hover:text-emerald-400">
        <ChevronLeft className="w-4 h-4" /> Back to Academy
      </button>

      <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-[11px] font-semibold text-emerald-400 uppercase">
            {track.trackType === 'CORE' ? `Core Track ${track.trackNumber}` : 'Special Topic Track'}
          </span>
          <span className={`text-[10px] px-2 py-0.5 rounded border font-medium ${DIFF_STYLE[track.difficulty] || ''}`}>{track.difficulty}</span>
        </div>
        <h1 className="text-xl font-bold text-slate-100">{track.title}</h1>
        <p className="text-xs text-slate-300 max-w-3xl">{track.description}</p>
        <div className="flex flex-wrap items-center gap-4 text-[11px] text-slate-400 pt-1">
          <span>{track.lessonCount} Lessons</span>
          <span>{track.totalDurationMin} mins total</span>
          <span>{track.questionCount} Quiz Questions</span>
          <span>Prerequisites: {track.prerequisites}</span>
        </div>
        <div className="space-y-1.5 pt-2">
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-400">Track Progress</span>
            <span className="text-emerald-400 font-semibold tabular-nums">{track.completedCount}/{track.lessonCount} ({track.progressPct}%)</span>
          </div>
          <div className="h-2 rounded-full bg-slate-800 overflow-hidden">
            <div className="h-full bg-emerald-500" style={{ width: `${track.progressPct}%` }} />
          </div>
        </div>
        <div className="flex flex-wrap gap-2 pt-2">
          {track.lessons[0] && (
            <Link
              to={`/learning/lesson/${track.lessons.find((l) => l.status !== 'COMPLETED')?.slug || track.lessons[0].slug}`}
              className="px-4 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs"
            >
              {track.completedCount > 0 ? 'Continue Learning' : 'Start Track'}
            </Link>
          )}
          <button
            type="button"
            onClick={startExam}
            className="px-4 py-2 rounded-lg border border-slate-700 bg-slate-800 hover:bg-slate-700 text-slate-100 font-medium text-xs"
          >
            {track.examPassed ? 'Retake Track Exam ✓' : 'Take Track Assessment Exam'}
          </button>
          {track.certificateEligible && (
            <button
              type="button"
              onClick={viewCertificate}
              className="px-4 py-2 rounded-lg border border-amber-500/40 bg-amber-500/15 text-amber-200 font-semibold text-xs inline-flex items-center gap-1.5"
            >
              <Award className="w-3.5 h-3.5" /> View Certificate
            </button>
          )}
        </div>
      </div>

      {cert && (
        <div className="rounded-xl border-2 border-amber-500/50 bg-slate-900 p-6 text-center space-y-2">
          <div className="text-[11px] font-semibold tracking-widest text-amber-400 uppercase">TradeX Educational Completion Certificate</div>
          <div className="text-lg font-bold text-slate-100">{cert.learnerName}</div>
          <p className="text-xs text-slate-300">has completed all {cert.lessonCount} lessons and passed the assessment for</p>
          <div className="text-base font-bold text-emerald-400">{cert.trackTitle}</div>
          <div className="text-[11px] text-slate-400">Certificate ID: {cert.certificateId} • Issued: {cert.issuedDate}</div>
          <p className="text-[10px] text-amber-200/80 max-w-xl mx-auto pt-2 border-t border-slate-800">{cert.disclaimer}</p>
        </div>
      )}

      {examQuestions && (
        <QuizRunner
          questions={examQuestions}
          attemptType="TRACK_EXAM"
          trackSlug={track.slug}
          title={`${track.title} — Final Assessment`}
          onSubmitted={() => loadTrack()}
          onRetake={startExam}
        />
      )}

      <div className="space-y-4">
        {track.modules.map((mod) => (
          <div key={mod.name} className="rounded-xl border border-slate-800 bg-slate-900/50 overflow-hidden">
            <div className="px-4 py-2.5 bg-slate-900 border-b border-slate-800 text-xs font-semibold text-slate-200">
              {mod.name}
            </div>
            <div className="divide-y divide-slate-800/70">
              {mod.lessons.map((l) => (
                <Link
                  key={l.slug}
                  to={`/learning/lesson/${l.slug}`}
                  className="px-4 py-3 flex items-center justify-between gap-3 hover:bg-slate-800/40 transition-colors"
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      {l.status === 'COMPLETED'
                        ? <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />
                        : <BookOpen className="w-4 h-4 text-slate-500 shrink-0" />}
                      <span className="text-xs font-semibold text-slate-100 truncate">{l.title}</span>
                    </div>
                    <div className="text-[11px] text-slate-400 mt-0.5 pl-6 truncate">{l.summary}</div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0 text-[10px] text-slate-400">
                    <span>{l.durationMin}m</span>
                    <span className="px-1.5 py-0.5 rounded bg-slate-800 text-slate-300">{l.quizCount}Q</span>
                    <ChevronRight className="w-4 h-4" />
                  </div>
                </Link>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

const LessonReaderView: React.FC<{ lessonSlug: string }> = ({ lessonSlug }) => {
  const [lesson, setLesson] = useState<LessonDetail | null>(null);
  const [note, setNote] = useState('');
  const [savingNote, setSavingNote] = useState(false);
  const [noteSaved, setNoteSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadLesson = useCallback(async () => {
    setError(null);
    try {
      const data = await apiRequest<LessonDetail>(`/learning/lessons/${lessonSlug}`);
      setLesson(data);
      setNote(data.note || '');
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Unable to load lesson.');
    }
  }, [lessonSlug]);

  useEffect(() => {
    loadLesson();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, [loadLesson]);

  const markComplete = async () => {
    if (!lesson) return;
    await apiRequest(`/learning/lessons/${lesson.slug}/progress`, {
      method: 'POST',
      body: JSON.stringify({ progressPct: 100 }),
    });
    setLesson({ ...lesson, status: 'COMPLETED', progressPct: 100 });
  };

  const toggleBookmark = async () => {
    if (!lesson) return;
    const res = await apiRequest<{ bookmarked: boolean }>(`/learning/lessons/${lesson.slug}/bookmark`, {
      method: 'POST',
    });
    setLesson({ ...lesson, bookmarked: res.bookmarked });
  };

  const saveNote = async () => {
    if (!lesson) return;
    setSavingNote(true);
    setNoteSaved(false);
    try {
      await apiRequest(`/learning/lessons/${lesson.slug}/note`, {
        method: 'PUT',
        body: JSON.stringify({ content: note }),
      });
      setNoteSaved(true);
      setTimeout(() => setNoteSaved(false), 2500);
    } finally {
      setSavingNote(false);
    }
  };

  if (error) return <div className="text-xs text-rose-400 p-4">{error}</div>;
  if (!lesson) return <div className="text-xs text-slate-400 p-4">Loading lesson...</div>;

  return (
    <div className="max-w-5xl mx-auto space-y-5">
      {/* Breadcrumb */}
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
        <div className="flex items-center gap-1.5 min-w-0">
          <Link to="/learning" className="hover:text-emerald-400">Academy</Link>
          <span>/</span>
          <Link to={`/learning/track/${lesson.trackSlug}`} className="hover:text-emerald-400 truncate">{lesson.trackTitle}</Link>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={toggleBookmark}
            aria-label={lesson.bookmarked ? 'Remove bookmark' : 'Bookmark lesson'}
            className={`px-2.5 py-1.5 rounded-lg border text-xs inline-flex items-center gap-1.5 ${
              lesson.bookmarked ? 'border-amber-500/40 bg-amber-500/15 text-amber-300' : 'border-slate-700 text-slate-300 hover:bg-slate-800'
            }`}
          >
            <Bookmark className="w-3.5 h-3.5" /> {lesson.bookmarked ? 'Saved' : 'Bookmark'}
          </button>
          <button
            type="button"
            onClick={markComplete}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold ${
              lesson.status === 'COMPLETED'
                ? 'bg-emerald-500/20 border border-emerald-500/40 text-emerald-300'
                : 'bg-emerald-500 hover:bg-emerald-400 text-slate-950'
            }`}
          >
            {lesson.status === 'COMPLETED' ? 'Completed ✓' : 'Mark Complete'}
          </button>
        </div>
      </div>

      {/* Lesson Header */}
      <article className="rounded-xl border border-slate-800 bg-slate-900/60 p-5 sm:p-6 space-y-5">
        <header className="space-y-2 border-b border-slate-800 pb-4">
          <div className="flex flex-wrap items-center gap-2 text-[10px]">
            <span className="px-2 py-0.5 rounded bg-slate-800 text-slate-300">{lesson.moduleGroup}</span>
            <span className={`px-2 py-0.5 rounded border font-medium ${DIFF_STYLE[lesson.difficulty] || ''}`}>{lesson.difficulty}</span>
            <span className="inline-flex items-center gap-1 text-slate-400"><Clock className="w-3 h-3" /> {lesson.durationMin} min</span>
            {lesson.effectiveDate && (
              <span className="px-2 py-0.5 rounded bg-amber-500/15 text-amber-300 border border-amber-500/30">
                Effective: {lesson.effectiveDate}
              </span>
            )}
          </div>
          <h1 className="text-xl sm:text-2xl font-bold text-slate-100">{lesson.title}</h1>
          <SafeMarkdown content={lesson.introduction} className="text-sm" />
        </header>

        {/* Objectives */}
        <section className="rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-4 space-y-2">
          <h2 className="text-xs font-semibold uppercase tracking-wide text-emerald-400">Learning Objectives</h2>
          <ul className="list-disc list-inside space-y-1 text-xs text-slate-200">
            {lesson.objectives.map((o, i) => <li key={i}>{o}</li>)}
          </ul>
        </section>

        {/* Main Explanation */}
        <section>
          <SafeMarkdown content={lesson.explanationMd} />
        </section>

        {/* Formulas */}
        {lesson.formulasMd && lesson.formulasMd.trim() && (
          <section className="rounded-lg border border-sky-500/30 bg-sky-500/5 p-4 space-y-1.5">
            <h2 className="text-xs font-semibold uppercase tracking-wide text-sky-400 inline-flex items-center gap-1.5">
              <Calculator className="w-3.5 h-3.5" /> Key Formulas
            </h2>
            <pre className="text-xs font-mono text-sky-200 whitespace-pre-wrap">{lesson.formulasMd}</pre>
          </section>
        )}

        {/* Worked Examples */}
        <section className="rounded-lg border border-slate-800 bg-slate-950/60 p-4 space-y-2">
          <SafeMarkdown content={lesson.examplesMd} />
        </section>

        {/* Key Terms */}
        {lesson.keyTerms && lesson.keyTerms.length > 0 && (
          <section className="space-y-2">
            <h2 className="text-xs font-semibold uppercase tracking-wide text-slate-400">Key Terminology</h2>
            <div className="grid sm:grid-cols-2 gap-2.5">
              {lesson.keyTerms.map((kt, i) => (
                <div key={i} className="rounded-lg border border-slate-800 bg-slate-950/50 p-3">
                  <div className="text-xs font-semibold text-emerald-300">{kt.term}</div>
                  <div className="text-[11px] text-slate-300 mt-0.5">{kt.definition}</div>
                </div>
              ))}
            </div>
          </section>
        )}

        {/* Mistakes & Risk Warnings */}
        <div className="grid md:grid-cols-2 gap-3">
          {lesson.commonMistakes.length > 0 && (
            <section className="rounded-lg border border-amber-500/30 bg-amber-500/5 p-4 space-y-1.5">
              <h2 className="text-xs font-semibold text-amber-300 inline-flex items-center gap-1.5">
                <AlertTriangle className="w-3.5 h-3.5" /> Common Mistakes
              </h2>
              <ul className="list-disc list-inside space-y-1 text-xs text-slate-300">
                {lesson.commonMistakes.map((m, i) => <li key={i}><SafeMarkdown content={m} inline /></li>)}
              </ul>
            </section>
          )}
          {lesson.riskWarnings.length > 0 && (
            <section className="rounded-lg border border-rose-500/30 bg-rose-500/5 p-4 space-y-1.5">
              <h2 className="text-xs font-semibold text-rose-300 inline-flex items-center gap-1.5">
                <ShieldAlert className="w-3.5 h-3.5" /> Risk Warning
              </h2>
              <ul className="list-disc list-inside space-y-1 text-xs text-slate-300">
                {lesson.riskWarnings.map((w, i) => <li key={i}><SafeMarkdown content={w} inline /></li>)}
              </ul>
            </section>
          )}
        </div>

        {/* Simulator Exercise */}
        <section className="rounded-lg border border-emerald-500/40 bg-emerald-500/10 p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="space-y-1">
            <h2 className="text-xs font-semibold text-emerald-300 uppercase tracking-wide">Practical TradeX Simulator Assignment</h2>
            <SafeMarkdown content={lesson.exerciseMd} className="text-xs" />
          </div>
          <Link
            to={lesson.relatedRoute}
            className="px-4 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs shrink-0 text-center"
          >
            {FEATURE_LABELS[lesson.relatedFeature] || 'Practice in TradeX'} →
          </Link>
        </section>
      </article>

      {/* Interactive Quiz */}
      <QuizRunner
        questions={lesson.quiz}
        attemptType="LESSON"
        trackSlug={lesson.trackSlug}
        lessonSlug={lesson.slug}
        title="Lesson Knowledge Check"
      />

      {/* Personal Notes */}
      <section className="rounded-xl border border-slate-800 bg-slate-900/60 p-4 space-y-2.5">
        <div className="flex items-center justify-between">
          <label htmlFor="lesson-note" className="text-xs font-semibold text-slate-200">Personal Study Notes</label>
          {noteSaved && <span className="text-[11px] text-emerald-400">Saved ✓</span>}
        </div>
        <textarea
          id="lesson-note"
          name="lessonNote"
          rows={3}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="Write key takeaways, questions, or paper-trade observations..."
          className="w-full rounded-lg bg-slate-950 border border-slate-800 p-3 text-xs text-slate-100 focus:outline-none focus:border-emerald-500"
        />
        <button
          type="button"
          disabled={savingNote}
          onClick={saveNote}
          className="px-3.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-700 text-xs font-medium text-slate-100"
        >
          {savingNote ? 'Saving...' : 'Save Note'}
        </button>
      </section>

      {/* Sources */}
      <section className="rounded-xl border border-slate-800 bg-slate-900/50 p-4 space-y-2">
        <h2 className="text-xs font-semibold uppercase tracking-wide text-slate-400">Official Source References</h2>
        <div className="space-y-1.5">
          {lesson.sources.map((s, i) => (
            <a
              key={i}
              href={s.url}
              target="_blank"
              rel="noopener noreferrer"
              className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-300 hover:text-emerald-300"
            >
              <span className="inline-flex items-center gap-1.5">
                <ExternalLink className="w-3 h-3 text-emerald-400" />
                <strong>{s.authority}</strong> — {s.title}
              </span>
              <span className="text-[10px] text-slate-500">Accessed {s.accessedDate}</span>
            </a>
          ))}
        </div>
      </section>

      {/* Prev / Next Navigation */}
      <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
        {lesson.prevLesson ? (
          <Link to={`/learning/lesson/${lesson.prevLesson.slug}`} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg border border-slate-800 bg-slate-900 hover:bg-slate-800 text-xs text-slate-200">
            <ChevronLeft className="w-4 h-4" /> {lesson.prevLesson.title}
          </Link>
        ) : <div />}
        {lesson.nextLesson && (
          <Link to={`/learning/lesson/${lesson.nextLesson.slug}`} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-xs font-semibold text-slate-950">
            Next: {lesson.nextLesson.title} <ChevronRight className="w-4 h-4" />
          </Link>
        )}
      </div>
    </div>
  );
};

const StatCard: React.FC<{ label: string; value: string; sub: string; icon: React.ReactNode }> = ({ label, value, sub, icon }) => (
  <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 space-y-1">
    <div className="flex items-center justify-between text-[11px] text-slate-400">
      <span>{label}</span>
      {icon}
    </div>
    <div className="text-lg font-bold text-slate-100 tabular-nums">{value}</div>
    <div className="text-[10px] text-slate-400">{sub}</div>
  </div>
);
