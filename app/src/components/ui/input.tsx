'use client';
import { forwardRef, type InputHTMLAttributes } from 'react';
import { cn } from './cn';

export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement> & { sufixo?: string; prefixo?: string }>(
  function Input({ sufixo, prefixo, className, ...props }, ref) {
    if (!sufixo && !prefixo) return <input ref={ref} {...props} className={cn('field', className)} />;
    return (
      <div className="relative">
        {prefixo && <span className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 font-medium text-muted">{prefixo}</span>}
        <input ref={ref} {...props} className={cn('field', prefixo && 'pl-11', sufixo && 'pr-10', className)} />
        {sufixo && <span className="pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 font-medium text-muted">{sufixo}</span>}
      </div>
    );
  },
);
