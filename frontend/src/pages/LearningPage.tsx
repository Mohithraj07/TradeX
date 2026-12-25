import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';

interface LearningModule {
  id: string;
  title: string;
  category: string;
  difficulty: string;
  durationMin: number;
  summary: string;
  contentMd: string;
}

/**
 * Safe, zero-dependency Markdown renderer (no dangerouslySetInnerHTML).
 * Supports headings (##, ###), bullet/numbered lists, blockquotes, inline bold and code.
 */
function renderInline(text: string): React.ReactNode[] {
  const parts = text.split(/(\*\*[^*]+\*\*|`[^`]+`)/g);
  return parts.map((part, idx) => {
    if (part.startsWith('**') && part.endsWith('**')) {
      return <strong key={idx} className="font-semibold text-slate-100">{part.slice(2, -2)}</strong>;
    }
    if (part.startsWith('`') && part.endsWith('`')) {
      return <code key={idx} className="px-1 py-0.5 rounded bg-slate-800 text-emerald-300 text-[11px] font-mono">{part.slice(1, -1)}</code>;
    }
    return <React.Fragment key={idx}>{part}</React.Fragment>;
  });
}

function renderMarkdown(md: string): React.ReactNode {
  const normalized = md.replace(/\\n/g, '\n');
  const lines = normalized.split('\n');
  const blocks: React.ReactNode[] = [];
  let listItems: React.ReactNode[] = [];

  const flushList = (key: string) => {
    if (listItems.length > 0) {
      blocks.push(<ul key={key} className="list-disc list-inside space-y-1 text-slate-300 pl-1">{listItems}</ul>);
      listItems = [];
    }
  };

  lines.forEach((rawLine, i) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(`ul-${i}`);
      return;
    }
    if (line.startsWith('### ')) {
      flushList(`ul-${i}`);
      blocks.push(<h3 key={i} className="text-sm font-semibold text-emerald-300 pt-2">{renderInline(line.slice(4))}</h3>);
    } else if (line.startsWith('## ')) {
      flushList(`ul-${i}`);
      blocks.push(<h2 key={i} className="text-base font-bold text-slate-100 pt-1">{renderInline(line.slice(3))}</h2>);
    } else if (line.startsWith('> ')) {
      flushList(`ul-${i}`);
      blocks.push(
        <blockquote key={i} className="border-l-2 border-amber-400/70 bg-amber-500/10 px-3 py-2 rounded-r text-amber-200/90">
          {renderInline(line.slice(2))}
        </blockquote>
      );
    } else if (line.startsWith('- ') || /^\d+\.\s/.test(line)) {
      const content = line.startsWith('- ') ? line.slice(2) : line.replace(/^\d+\.\s/, '');
      listItems.push(<li key={i}>{renderInline(content)}</li>);
    } else {
      flushList(`ul-${i}`);
      blocks.push(<p key={i} className="text-slate-300 leading-relaxed">{renderInline(line)}</p>);
    }
  });
  flushList('ul-end');
  return <div className="space-y-2.5 text-xs">{blocks}</div>;
}

export const LearningPage: React.FC = () => {
  const [modules, setModules] = useState<LearningModule[]>([]);
  const [selected, setSelected] = useState<LearningModule | null>(null);
  const [completedIds, setCompletedIds] = useState<Record<string, boolean>>({});

  useEffect(() => {
    apiRequest<LearningModule[]>('/learning/modules').then((m) => {
      setModules(m);
      setSelected(m[0] || null);
    }).catch(() => {});
  }, []);

  const markComplete = async (id: string) => {
    await apiRequest('/learning/progress', {
      method: 'POST',
      body: JSON.stringify({ moduleId: id, progressPct: 100 }),
    });
    setCompletedIds((prev) => ({ ...prev, [id]: true }));
  };

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-lg font-semibold">Financial Learning Centre</h1>
        <p className="text-xs text-slate-400">Original educational guides tied directly to TradeX features</p>
      </div>
      <div className="grid md:grid-cols-3 gap-4">
        <div className="space-y-2">
          {modules.map((m) => (
            <button key={m.id} onClick={() => setSelected(m)}
              className={`w-full text-left rounded-lg border p-3 transition-colors ${selected?.id === m.id ? 'border-emerald-500/50 bg-emerald-500/10' : 'border-slate-800 bg-slate-900/50 hover:bg-slate-800/50'}`}>
              <div className="text-[10px] text-emerald-400">{m.category} • {m.difficulty} • {m.durationMin}m</div>
              <div className="text-xs font-semibold text-slate-100 mt-0.5 flex items-center justify-between gap-2">
                <span>{m.title}</span>
                {completedIds[m.id] && <span className="text-[10px] text-emerald-400">✓</span>}
              </div>
            </button>
          ))}
        </div>
        <div className="md:col-span-2 rounded-lg border border-slate-800 bg-slate-900/50 p-5">
          {selected ? (
            <div className="space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-slate-100">{selected.title}</h2>
                  <p className="text-xs text-slate-400 mt-1">{selected.summary}</p>
                </div>
                <button onClick={() => markComplete(selected.id)}
                  className={`px-3 py-1.5 rounded font-semibold text-xs shrink-0 ${completedIds[selected.id] ? 'bg-emerald-500/20 border border-emerald-500/40 text-emerald-300' : 'bg-emerald-500 text-slate-950'}`}>
                  {completedIds[selected.id] ? 'Completed ✓' : 'Mark Complete'}
                </button>
              </div>
              <div className="border-t border-slate-800 pt-3">
                {renderMarkdown(selected.contentMd)}
              </div>
            </div>
          ) : (
            <p className="text-xs text-slate-500">Select a module to start learning.</p>
          )}
        </div>
      </div>
    </div>
  );
};
