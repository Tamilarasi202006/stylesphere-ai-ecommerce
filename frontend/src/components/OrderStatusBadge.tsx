interface OrderStatusBadgeProps {
  status: string;
}

export default function OrderStatusBadge({ status }: OrderStatusBadgeProps) {
  let colorClass = 'bg-gray-100 text-gray-700';

  if (status === 'PLACED' || status === 'CONFIRMED') {
    colorClass = 'bg-purple-100 text-primary';
  } else if (status === 'SHIPPED' || status === 'DELIVERED') {
    colorClass = 'bg-green-100 text-green-700';
  } else if (status === 'CANCELLED') {
    colorClass = 'bg-red-100 text-red-700';
  }

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold ${colorClass}`}
    >
      {status}
    </span>
  );
}
