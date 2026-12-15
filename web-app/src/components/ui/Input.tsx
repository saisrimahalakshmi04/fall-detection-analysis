import { Eye, EyeOff } from 'lucide-react'
import { useId, useState } from 'react'
import type { InputHTMLAttributes, ReactNode, SelectHTMLAttributes, TextareaHTMLAttributes } from 'react'
import { cn } from '../../utils'

interface BaseFieldProps {
  label?: string
  helperText?: string
  error?: string
  required?: boolean
}

export interface InputProps extends InputHTMLAttributes<HTMLInputElement>, BaseFieldProps {
  leftIcon?: ReactNode
  rightAddon?: ReactNode
}

const CONTROL_BASE =
  'w-full rounded-xl border bg-white text-sm text-[#1E293B] placeholder:text-[#94A3B8] transition-colors duration-150 focus:outline-none disabled:cursor-not-allowed disabled:bg-[#F8FBFF] disabled:text-[#94A3B8]'

const CONTROL_BORDER_OK = 'border-[#E2ECF6] focus:border-[#2563EB] focus:ring-2 focus:ring-[#2563EB]/15'
const CONTROL_BORDER_ERR = 'border-[#DC2626] focus:border-[#DC2626] focus:ring-2 focus:ring-[#DC2626]/15'

export function Input({
  label,
  helperText,
  error,
  required,
  leftIcon,
  rightAddon,
  className,
  id,
  ...props
}: InputProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId
  const messageId = `${fieldId}-msg`

  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={fieldId} className="block text-xs font-semibold text-[#1E293B]">
          {label}
          {required && <span className="ml-0.5 text-[#DC2626]">*</span>}
        </label>
      )}
      <div className="relative flex items-center">
        {leftIcon && (
          <span className="pointer-events-none absolute left-3.5 text-[#64748B]">
            {leftIcon}
          </span>
        )}
        <input
          id={fieldId}
          aria-invalid={Boolean(error)}
          aria-describedby={error || helperText ? messageId : undefined}
          className={cn(
            CONTROL_BASE,
            'h-10 px-3.5',
            Boolean(leftIcon) && 'pl-10',
            Boolean(rightAddon) && 'pr-10',
            error ? CONTROL_BORDER_ERR : CONTROL_BORDER_OK,
            className,
          )}
          {...props}
        />
        {rightAddon && <span className="absolute right-3 flex items-center">{rightAddon}</span>}
      </div>
      {error ? (
        <p id={messageId} role="alert" className="text-xs font-medium text-[#DC2626]">
          {error}
        </p>
      ) : helperText ? (
        <p id={messageId} className="text-xs text-[#64748B]">
          {helperText}
        </p>
      ) : null}
    </div>
  )
}

export type PasswordInputProps = Omit<InputProps, 'type' | 'rightAddon'>

export function PasswordInput(props: PasswordInputProps) {
  const [visible, setVisible] = useState(false)
  return (
    <Input
      {...props}
      type={visible ? 'text' : 'password'}
      rightAddon={
        <button
          type="button"
          onClick={() => setVisible((prev) => !prev)}
          className="cursor-pointer rounded-md p-1 text-[#64748B] transition-colors hover:text-[#1E293B]"
          aria-label={visible ? 'Hide password' : 'Show password'}
        >
          {visible ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
        </button>
      }
    />
  )
}

export interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement>, BaseFieldProps {}

export function Textarea({
  label,
  helperText,
  error,
  required,
  className,
  id,
  rows = 3,
  ...props
}: TextareaProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId
  const messageId = error || helperText ? `${fieldId}-message` : undefined

  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={fieldId} className="block text-xs font-semibold text-[#1E293B]">
          {label}
          {required && <span className="ml-0.5 text-[#DC2626]">*</span>}
        </label>
      )}
      <textarea
        id={fieldId}
        rows={rows}
        aria-invalid={Boolean(error)}
        aria-describedby={messageId}
        className={cn(
          CONTROL_BASE,
          'px-3.5 py-2.5',
          error ? CONTROL_BORDER_ERR : CONTROL_BORDER_OK,
          className,
        )}
        {...props}
      />
      {error ? (
        <p id={messageId} role="alert" className="text-xs font-medium text-[#DC2626]">{error}</p>
      ) : helperText ? (
        <p id={messageId} className="text-xs text-[#64748B]">{helperText}</p>
      ) : null}
    </div>
  )
}

export interface SelectOption {
  label: string
  value: string
}

export interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement>, BaseFieldProps {
  options: SelectOption[]
}

export function Select({
  label,
  helperText,
  error,
  required,
  options,
  className,
  id,
  ...props
}: SelectProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId
  const messageId = error || helperText ? `${fieldId}-message` : undefined

  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={fieldId} className="block text-xs font-semibold text-[#1E293B]">
          {label}
          {required && <span className="ml-0.5 text-[#DC2626]">*</span>}
        </label>
      )}
      <select
        id={fieldId}
        aria-invalid={Boolean(error)}
        aria-describedby={messageId}
        className={cn(
          CONTROL_BASE,
          'h-10 px-3',
          error ? CONTROL_BORDER_ERR : CONTROL_BORDER_OK,
          className,
        )}
        {...props}
      >
        {options.map((opt) => (
          <option key={opt.value} value={opt.value}>
            {opt.label}
          </option>
        ))}
      </select>
      {error ? (
        <p id={messageId} role="alert" className="text-xs font-medium text-[#DC2626]">{error}</p>
      ) : helperText ? (
        <p id={messageId} className="text-xs text-[#64748B]">{helperText}</p>
      ) : null}
    </div>
  )
}
