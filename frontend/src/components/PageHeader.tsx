import type { ReactNode } from "react";
import { Bot, Scale, History, Users, User } from "lucide-react";
import "./PageHeader.css";

const icons = { chat: Bot, decision: Scale, history: History, community: Users, profile: User };

type Props = { kind: keyof typeof icons; label: string; title: string; description: string; children?: ReactNode };

export default function PageHeader({ kind, label, title, description, children }: Props) {
  const Icon = icons[kind];
  return (
    <header className="pickme-page-header">
      <div className="pickme-header-copy">
        <div className="pickme-header-label"><span className="pickme-header-icon"><Icon size={20} aria-hidden="true" /></span>{label}</div>
        <h1 className="pickme-header-title">{title}</h1>
        <p className="pickme-header-description">{description}</p>
      </div>
      {children && <div className="pickme-header-actions">{children}</div>}
    </header>
  );
}
