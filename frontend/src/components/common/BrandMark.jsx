import { GraduationCap } from 'lucide-react';

export default function BrandMark({
  size = 'md',
  tone = 'dark',
  className = '',
}) {
  const boxSize =
    size === 'lg' ? 'h-12 w-12 rounded-xl' : size === 'sm' ? 'h-7 w-7 rounded-md' : 'h-8 w-8 rounded-lg';
  const iconSize = size === 'lg' ? 'h-7 w-7' : size === 'sm' ? 'h-4 w-4' : 'h-5 w-5';
  const textSize = size === 'lg' ? 'text-3xl tracking-tight' : size === 'sm' ? 'text-base' : 'text-lg';
  const badgeStyle =
    tone === 'light'
      ? 'bg-[#ffc933] text-[#16204f]'
      : 'bg-[#16204f] text-[#ffc933]';
  const wordColor = tone === 'light' ? 'text-white' : 'text-[#16204f]';

  return (
    <span className={`inline-flex items-center gap-2.5 font-extrabold ${textSize} ${wordColor} ${className}`}>
      <span className={`grid shrink-0 place-items-center ${boxSize} ${badgeStyle}`}>
        <GraduationCap className={iconSize} />
      </span>
      <span>GoToeic</span>
    </span>
  );
}
