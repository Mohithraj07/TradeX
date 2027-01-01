import React from 'react';

export function renderInline(text: string): React.ReactNode[] {
  const parts = text.split(/(\[[^\]]+\]\(https?:\/\/[^)\s]+\)|\*\*[^*]+\*\*|`[^`]+`|\*[^*]+\*)/g);
  return parts.map((part, idx) => {
    const linkMatch = part.match(/^\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)$/);
    if (linkMatch) {
      return (
        <a
          key={idx}
          href={linkMatch[2]}
          target="_blank"
          rel="noopener noreferrer"
          className="text-emerald-400 hover:text-emerald-300 underline underline-offset-2"
        >
          {renderInline(linkMatch[1])}
        </a>
      );
    }
    if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
      return <strong key={idx} className="font-semibold text-slate-100">{renderInline(part.slice(2, -2))}</strong>;
    }
    if (part.startsWith('`') && part.endsWith('`') && part.length > 2) {
      return <code key={idx} className="px-1.5 py-0.5 rounded bg-slate-800 text-emerald-300 text-[11px] font-mono">{part.slice(1, -1)}</code>;
    }
    if (part.startsWith('*') && part.endsWith('*') && part.length > 2) {
      return <em key={idx} className="italic text-slate-200">{renderInline(part.slice(1, -1))}</em>;
    }
    return <React.Fragment key={idx}>{part}</React.Fragment>;
  });
}

export const SafeMarkdown: React.FC<{ content: string; className?: string; inline?: boolean }> = ({
  content, className = '', inline = false,
}) => {
  if (!content || !content.trim()) return null;
  if (inline) {
    return <span className={className}>{renderInline(content)}</span>;
  }

  const normalized = content.replace(/\\n/g, '\n');
  const lines = normalized.split('\n');
  const blocks: React.ReactNode[] = [];
  let listItems: React.ReactNode[] = [];
  let ordered = false;

  const flushList = (key: string) => {
    if (listItems.length > 0) {
      blocks.push(
        ordered
          ? <ol key={key} className="list-decimal list-inside space-y-1.5 text-slate-300 pl-1">{listItems}</ol>
          : <ul key={key} className="list-disc list-inside space-y-1.5 text-slate-300 pl-1">{listItems}</ul>
      );
      listItems = [];
    }
  };

  lines.forEach((rawLine, i) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(`list-${i}`);
      return;
    }
    if (line.startsWith('### ')) {
      flushList(`list-${i}`);
      blocks.push(<h4 key={i} className="text-sm font-semibold text-emerald-300 pt-2">{renderInline(line.slice(4))}</h4>);
    } else if (line.startsWith('## ')) {
      flushList(`list-${i}`);
      blocks.push(<h3 key={i} className="text-base font-bold text-slate-100 pt-2">{renderInline(line.slice(3))}</h3>);
    } else if (line.startsWith('> ')) {
      flushList(`list-${i}`);
      blocks.push(
        <blockquote key={i} className="border-l-2 border-amber-400/70 bg-amber-500/10 px-3 py-2 rounded-r text-amber-200/90">
          {renderInline(line.slice(2))}
        </blockquote>
      );
    } else if (/^\d+\.\s/.test(line)) {
      if (listItems.length > 0 && !ordered) flushList(`list-${i}`);
      ordered = true;
      listItems.push(<li key={i}>{renderInline(line.replace(/^\d+\.\s/, ''))}</li>);
    } else if (line.startsWith('- ') || line.startsWith('* ')) {
      if (listItems.length > 0 && ordered) flushList(`list-${i}`);
      ordered = false;
      listItems.push(<li key={i}>{renderInline(line.slice(2))}</li>);
    } else {
      flushList(`list-${i}`);
      blocks.push(<p key={i} className="text-slate-300 leading-relaxed">{renderInline(line)}</p>);
    }
  });
  flushList('list-end');

  return <div className={`space-y-2.5 text-sm ${className}`}>{blocks}</div>;
};
