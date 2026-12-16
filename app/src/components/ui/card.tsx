import type { ReactNode } from 'react';
import { cn } from './cn';

export function Card({ className, children, ...props }: { className?: string; children: ReactNode } & React.HTMLAttributes<HTMLDivElement>) {
  return <div {...props} className={cn('card p-5', className)}>{children}</div>;
}
